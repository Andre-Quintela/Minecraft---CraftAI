package dev.craftai.mcp;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.GameState;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.Methods;
import dev.craftai.protocol.ProtocolVersion;
import dev.craftai.protocol.RpcException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Inicia, monitora e encerra instâncias do jogo via Gradle (ADR-005, ADR-006).
 * Uma instância por vez neste estágio (F0); a sessão MCP sobrevive a reinícios.
 */
final class InstanceManager implements BridgeServer.Listener {
    private static final Logger LOG = LoggerFactory.getLogger(InstanceManager.class);
    private static final Duration DEFAULT_START_TIMEOUT = Duration.ofSeconds(300);
    private static final Duration STOP_TIMEOUT = Duration.ofSeconds(45);
    private static final Duration RPC_TIMEOUT = Duration.ofSeconds(10);

    private final McpConfig config;
    private final SecureRandom random = new SecureRandom();
    private BridgeServer bridgeServer;
    private volatile Instance current;
    private int counter;

    InstanceManager(McpConfig config) {
        this.config = config;
    }

    void attach(BridgeServer server) {
        this.bridgeServer = server;
    }

    Instance current() {
        return current;
    }

    // ---------------------------------------------------------------- ciclo de vida

    synchronized Instance start(Instance.Type type, Duration timeout, Map<String, String> systemProperties, boolean resetWorld) {
        Map<String, String> props = validateSystemProperties(systemProperties);
        Instance existing = current;
        if (existing != null && isAlive(existing)) {
            if (existing.type == type && existing.state != Instance.State.BUILDING_AND_LAUNCHING) {
                if (systemProperties != null && !props.equals(existing.systemProperties)) {
                    throw new ToolException(ErrorCode.RESTART_REQUIRED,
                            "A instância ativa usa outras propriedades JVM: " + existing.systemProperties,
                            "Use instance_restart com systemProperties para relançar com as novas propriedades.");
                }
                return existing; // já está rodando: idempotente
            }
            throw new ToolException(ErrorCode.INVALID_REQUEST,
                    "Já existe uma instância " + existing.type.wire() + " ativa (" + existing.state + ").",
                    "Use instance_stop antes de iniciar outra, ou instance_restart para recompilar e relançar.");
        }
        Instance inst = new Instance(nextId(type), type, newToken());
        inst.systemProperties = props;
        inst.resetWorld = resetWorld;
        current = inst;
        launch(inst);
        awaitReady(inst, timeout == null ? DEFAULT_START_TIMEOUT : timeout);
        return inst;
    }

    synchronized Instance restart(Duration timeout, Map<String, String> systemProperties, boolean resetWorld) {
        Instance old = current;
        Instance.Type type = old == null ? Instance.Type.CLIENT : old.type;
        Map<String, String> props = systemProperties != null ? systemProperties
                : old == null ? Map.of() : old.systemProperties;
        if (old != null && isAlive(old)) stopInternal(old);
        current = null;
        return start(type, timeout, props, resetWorld);
    }

    private static final java.util.regex.Pattern PROP_KEY = java.util.regex.Pattern.compile("[A-Za-z0-9_.\\-]{1,100}");

    /** Só chaves simples; o prefixo craftai. é reservado à ponte (token/url não podem ser sobrescritos). */
    static Map<String, String> validateSystemProperties(Map<String, String> props) {
        if (props == null || props.isEmpty()) return Map.of();
        Map<String, String> out = new java.util.TreeMap<>();
        for (var e : props.entrySet()) {
            String k = e.getKey();
            String v = e.getValue() == null ? "" : e.getValue();
            if (!PROP_KEY.matcher(k).matches() || k.startsWith("craftai.") || k.startsWith("java.") || k.startsWith("jdk.")) {
                throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Propriedade JVM não permitida: " + k,
                        "Use chaves simples do seu mod (ex.: meumod.debug). Prefixos craftai., java. e jdk. são reservados.");
            }
            if (v.contains("\n") || v.length() > 1000) {
                throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Valor inválido para " + k, null);
            }
            out.put(k, v);
        }
        return Map.copyOf(out);
    }

    synchronized Instance stop() {
        Instance inst = current;
        if (inst == null || !isAlive(inst)) {
            throw new ToolException(ErrorCode.NOT_READY, "Nenhuma instância em execução.", "Use instance_start para iniciar uma.");
        }
        stopInternal(inst);
        return inst;
    }

    /** Encerra o servidor MCP: derruba a instância, se houver. */
    void shutdown() {
        Instance inst = current;
        if (inst != null && isAlive(inst)) {
            try {
                stopInternal(inst);
            } catch (RuntimeException e) {
                LOG.warn("Falha ao encerrar instância no desligamento", e);
            }
        }
    }

    private void stopInternal(Instance inst) {
        inst.stopRequested = true;
        inst.state = Instance.State.STOPPING;
        BridgeServer.BridgeConnection conn = inst.connection;
        if (conn != null) {
            try {
                conn.endpoint().request(Methods.GAME_STOP, new JsonObject(), RPC_TIMEOUT).get(RPC_TIMEOUT.toSeconds() + 1, TimeUnit.SECONDS);
            } catch (Exception e) {
                LOG.warn("Encerramento gracioso falhou: {}", e.toString());
            }
        }
        if (!waitForExit(inst, STOP_TIMEOUT)) {
            LOG.warn("Instância {} não encerrou a tempo; forçando.", inst.id);
            forceKill(inst);
            waitForExit(inst, Duration.ofSeconds(15));
        }
        inst.state = Instance.State.STOPPED;
    }

    private boolean waitForExit(Instance inst, Duration timeout) {
        Process p = inst.process;
        long pid = inst.gamePid();
        long deadline = System.nanoTime() + timeout.toNanos();
        try {
            if (p != null && !p.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) return false;
            // O jogo roda como filho do daemon do Gradle: confirmar pelo PID reportado pela ponte.
            while (pid > 0 && ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false)) {
                if (System.nanoTime() > deadline) return false;
                Thread.sleep(200);
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void forceKill(Instance inst) {
        long pid = inst.gamePid();
        if (pid > 0) ProcessHandle.of(pid).ifPresent(ProcessHandle::destroyForcibly);
        Process p = inst.process;
        if (p != null) {
            p.descendants().forEach(ProcessHandle::destroyForcibly);
            p.destroyForcibly();
        }
    }

    private boolean isAlive(Instance inst) {
        if (inst.state == Instance.State.STOPPED || inst.state == Instance.State.CRASHED || inst.state == Instance.State.FAILED) {
            return false;
        }
        Process p = inst.process;
        long pid = inst.gamePid();
        return (p != null && p.isAlive()) || (pid > 0 && ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false));
    }

    // ---------------------------------------------------------------- lançamento

    private void launch(Instance inst) {
        Path gameDir = config.moduleDir().resolve("run/craftai").resolve(inst.type.wire());
        try {
            prepareGameDir(inst.type, gameDir, inst.resetWorld);
        } catch (IOException e) {
            throw new ToolException(ErrorCode.INTERNAL_ERROR, "Não foi possível preparar " + gameDir + ": " + e.getMessage(), null);
        }

        List<String> cmd = new ArrayList<>();
        Path gradlew = config.projectDir().resolve(McpConfig.isWindows() ? "gradlew.bat" : "gradlew");
        if (McpConfig.isWindows()) {
            cmd.add("cmd.exe");
            cmd.add("/c");
        }
        cmd.add(gradlew.toString());
        cmd.add(config.module() + ":" + inst.type.task);
        cmd.add("-P" + ProtocolVersion.PROP_URL + "=" + bridgeServer.url());
        cmd.add("-P" + ProtocolVersion.PROP_TOKEN + "=" + inst.token);
        cmd.add("-P" + ProtocolVersion.PROP_INSTANCE + "=" + inst.id);
        if (!inst.systemProperties.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            new java.util.TreeMap<>(inst.systemProperties).forEach((k, v) -> sb.append(k).append('=').append(v).append('\n'));
            cmd.add("-Pcraftai.jvmProps=" + java.util.Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        }
        cmd.add("--console=plain");
        // Os runs do CraftAI recebem token/URL novos a cada início: o cache de configuração não ajuda e alguns mods o ativam.
        cmd.add("--no-configuration-cache");

        Path logFile = config.craftaiDir().resolve("instances").resolve(inst.id + ".log");
        try {
            Files.createDirectories(logFile.getParent());
            ProcessBuilder pb = new ProcessBuilder(cmd).directory(config.projectDir().toFile()).redirectErrorStream(true);
            pb.environment().put("JAVA_TOOL_OPTIONS", ""); // evita poluição da saída
            inst.process = pb.start();
        } catch (IOException e) {
            inst.state = Instance.State.FAILED;
            throw new ToolException(ErrorCode.INTERNAL_ERROR, "Falha ao executar o Gradle: " + e.getMessage(),
                    "Verifique se o projeto em " + config.projectDir() + " tem gradlew funcional.");
        }
        LOG.info("Instância {} lançada: {}", inst.id, String.join(" ", cmd).replace(inst.token, "***"));

        Thread reader = new Thread(() -> pump(inst, logFile), "craftai-output-" + inst.id);
        reader.setDaemon(true);
        reader.start();

        inst.process.onExit().thenRun(() -> onProcessExit(inst));
    }

    private void pump(Instance inst, Path logFile) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(inst.process.getInputStream(), StandardCharsets.UTF_8));
             Writer w = Files.newBufferedWriter(logFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = r.readLine()) != null) {
                String clean = line.replace(inst.token, "***");
                inst.appendOutput(clean);
                w.write(clean);
                w.write('\n');
                w.flush();
            }
        } catch (IOException e) {
            LOG.debug("Leitura da saída encerrada: {}", e.toString());
        }
    }

    private void onProcessExit(Instance inst) {
        // A saída pode ainda estar sendo drenada.
        try {
            Thread.sleep(300);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        List<String> out = inst.outputSnapshot();
        if (!inst.ready.isDone()) {
            inst.state = Instance.State.FAILED;
            inst.ready.completeExceptionally(launchFailure(out));
            return;
        }
        detectCrash(inst);
    }

    /**
     * Se o jogo morreu sem parada pedida, marca CRASHED com o crash report. O processo Gradle pode sobreviver alguns
     * segundos ao jogo, por isso a checagem é pelo PID do jogo (informado no hello).
     */
    synchronized boolean detectCrash(Instance inst) {
        if (inst.state == Instance.State.CRASHED) return true;
        if (inst.stopRequested || !inst.ready.isDone()) return false;
        long pid = inst.gamePid();
        if (pid > 0 && ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false)) return false;
        if (pid <= 0 && inst.process != null && inst.process.isAlive()) return false;
        inst.state = Instance.State.CRASHED;
        inst.connection = null;
        String report = OutputAnalyzer.crashReportPath(inst.outputSnapshot());
        if (report == null) report = newestCrashReport(inst);
        inst.crashReportPath = report;
        String cause = report == null ? null : OutputAnalyzer.crashCause(Path.of(report));
        inst.failureSummary = "O jogo crashou" + (cause == null ? "." : ": " + cause);
        LOG.warn("Instância {} crashou: {}", inst.id, inst.failureSummary);
        return true;
    }

    private String newestCrashReport(Instance inst) {
        Path dir = config.moduleDir().resolve("run/craftai").resolve(inst.type.wire()).resolve("crash-reports");
        if (!Files.isDirectory(dir)) return null;
        try (var files = Files.list(dir)) {
            return files.filter(f -> f.toString().endsWith(".txt"))
                    .filter(f -> f.toFile().lastModified() >= inst.startedAt.toEpochMilli())
                    .max(java.util.Comparator.comparingLong(f -> f.toFile().lastModified()))
                    .map(Path::toString).orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    private ToolException crashedError(Instance inst) {
        return new ToolException(ErrorCode.GAME_CRASHED, inst.failureSummary,
                "Leia o crash report, corrija o código e use instance_start.",
                inst.crashReportPath == null ? null : "crashReport: " + inst.crashReportPath);
    }

    /** Espera curta pela morte do jogo após uma desconexão inesperada. */
    private boolean awaitCrash(Instance inst) {
        for (int i = 0; i < 20; i++) {
            if (detectCrash(inst)) return true;
            try {
                Thread.sleep(250);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }

    private ToolException launchFailure(List<String> out) {
        if (OutputAnalyzer.isBuildFailure(out)) {
            List<String> errors = OutputAnalyzer.compileErrors(out, 20);
            String details = errors.isEmpty() ? OutputAnalyzer.gradleFailure(out) : String.join("\n", errors);
            return new ToolException(ErrorCode.BUILD_FAILED, "A compilação falhou (" + errors.size() + " erro(s)).",
                    "Corrija os erros e chame instance_start novamente.", details);
        }
        String crash = OutputAnalyzer.crashReportPath(out);
        String gradle = OutputAnalyzer.gradleFailure(out);
        String details = (crash != null ? "Crash report: " + crash + "\n" : "")
                + (gradle.isEmpty() ? "" : gradle + "\n")
                + "Últimas linhas:\n" + String.join("\n", OutputAnalyzer.tail(out, 40));
        return new ToolException(ErrorCode.GAME_CRASHED, "O jogo terminou antes de conectar ao CraftAI.",
                "Leia o crash report/as últimas linhas, corrija e chame instance_start.", details);
    }

    private void awaitReady(Instance inst, Duration timeout) {
        try {
            inst.ready.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            forceKill(inst);
            inst.state = Instance.State.FAILED;
            throw new ToolException(ErrorCode.TIMEOUT, "A instância não conectou ao CraftAI em " + timeout.toSeconds() + " s.",
                    "Veja instance_logs; se o build é lento, repita com timeoutSeconds maior.",
                    String.join("\n", OutputAnalyzer.tail(inst.outputSnapshot(), 30)));
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof ToolException te) throw te;
            throw new ToolException(ErrorCode.INTERNAL_ERROR, cause.toString(), null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ToolException(ErrorCode.INTERNAL_ERROR, "Interrompido", null);
        }
    }

    /** Prepara o diretório de jogo do servidor dedicado: mundo plano, offline, sem estruturas (R-01, ADR-019). */
    static final String SERVER_WORLD = "craftai-test-world";

    private static void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (var walk = Files.walk(dir)) {
            for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
                Files.delete(p);
            }
        }
    }

    private void prepareGameDir(Instance.Type type, Path gameDir, boolean resetWorld) throws IOException {
        Files.createDirectories(gameDir);
        if (type == Instance.Type.SERVER) {
            Path props = gameDir.resolve("server.properties");
            if (!Files.exists(props)) {
                Files.writeString(props, String.join("\n",
                        "# Gerado pelo CraftAI — mundo de teste isolado",
                        "level-name=" + SERVER_WORLD,
                        "level-type=minecraft\\:flat",
                        "generator-settings={\"layers\"\\:[{\"block\"\\:\"minecraft\\:bedrock\",\"height\"\\:1},"
                                + "{\"block\"\\:\"minecraft\\:stone\",\"height\"\\:3},{\"block\"\\:\"minecraft\\:grass_block\",\"height\"\\:1}],"
                                + "\"biome\"\\:\"minecraft\\:plains\",\"features\"\\:false,\"lakes\"\\:false}",
                        "generate-structures=false",
                        "online-mode=false",
                        "spawn-protection=0",
                        "server-ip=127.0.0.1",
                        "server-port=25585",
                        "motd=CraftAI test server",
                        "max-players=4",
                        "view-distance=4",
                        "simulation-distance=4",
                        "spawn-monsters=false",
                        ""));
            }
            enforceServerProperties(props);
            if (resetWorld) {
                // Mundo efêmero por execução (ADR-019): cada instância de servidor começa do zero.
                deleteRecursively(gameDir.resolve(SERVER_WORLD));
            }
        }
    }

    /**
     * Chaves obrigatórias reaplicadas a cada lançamento, mesmo em server.properties já existente:
     * só loopback, offline e sem pausa quando vazio (o servidor de teste roda sem jogadores).
     */
    private static void enforceServerProperties(Path props) throws IOException {
        Map<String, String> required = new LinkedHashMap<>();
        required.put("server-ip", "127.0.0.1");
        required.put("online-mode", "false");
        required.put("pause-when-empty-seconds", "0");
        List<String> lines = new ArrayList<>(Files.readAllLines(props));
        for (var e : required.entrySet()) {
            boolean found = false;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).startsWith(e.getKey() + "=")) {
                    lines.set(i, e.getKey() + "=" + e.getValue());
                    found = true;
                }
            }
            if (!found) lines.add(e.getKey() + "=" + e.getValue());
        }
        Files.write(props, lines);
    }

    // ---------------------------------------------------------------- eventos da ponte

    @Override
    public String expectedToken() {
        Instance inst = current;
        return inst == null ? null : inst.token;
    }

    @Override
    public void onHello(BridgeServer.BridgeConnection connection, JsonObject info) {
        Instance inst = current;
        if (inst == null) return;
        inst.connection = connection;
        inst.info = info;
        boolean world = info.has("worldLoaded") && info.get("worldLoaded").getAsBoolean();
        inst.state = world ? Instance.State.IN_WORLD : Instance.State.READY;
        LOG.info("Instância {} conectada (pid {})", inst.id, inst.gamePid());
        // Cliente: pronto no menu principal. Servidor dedicado: pronto quando o mundo terminar de carregar.
        if (inst.type == Instance.Type.CLIENT || world) markReady(inst);
    }

    @Override
    public void onState(BridgeServer.BridgeConnection connection, JsonObject params) {
        Instance inst = current;
        if (inst == null || inst.connection != connection) return;
        GameState state = GameState.fromWire(Json.str(params, "state", "ready"));
        switch (state) {
            case WORLD_LOADED -> {
                inst.state = Instance.State.IN_WORLD;
                markReady(inst);
            }
            case WORLD_UNLOADED, READY -> {
                if (inst.state != Instance.State.STOPPING) inst.state = Instance.State.READY;
            }
            case STOPPING -> inst.state = Instance.State.STOPPING;
        }
    }

    private void markReady(Instance inst) {
        if (inst.readyAt == null) inst.readyAt = Instant.now();
        inst.ready.complete(null);
    }

    @Override
    public void onClose(BridgeServer.BridgeConnection connection, String reason) {
        Instance inst = current;
        if (inst != null && inst.connection == connection) {
            inst.connection = null;
            if (!inst.stopRequested) {
                CompletableFuture.runAsync(() -> awaitCrash(inst));
            }
        }
    }

    // ---------------------------------------------------------------- chamadas à ponte

    /** Requisição à ponte da instância atual, convertendo erros em {@link ToolException}. */
    JsonElement call(String method, JsonObject params, Duration timeout) {
        Instance inst = current;
        if (inst != null && inst.state == Instance.State.CRASHED) throw crashedError(inst);
        if (inst == null || inst.connection == null) {
            if (inst != null && awaitCrash(inst)) throw crashedError(inst);
            throw new ToolException(ErrorCode.NOT_READY, "Nenhuma instância conectada.", "Use instance_start.");
        }
        try {
            return inst.connection.endpoint().request(method, params, timeout).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RpcException rpc && rpc.code() == ErrorCode.DISCONNECTED && awaitCrash(inst)) {
                throw crashedError(inst);
            }
            if (e.getCause() instanceof RpcException rpc) {
                throw new ToolException(rpc.code(), rpc.getMessage(), null);
            }
            throw new ToolException(ErrorCode.INTERNAL_ERROR, e.getCause().toString(), null);
        }
    }

    // ---------------------------------------------------------------- util

    private String nextId(Instance.Type type) {
        return type.wire() + "-" + (++counter) + "-" + Long.toString(System.currentTimeMillis() % 100000, 36);
    }

    private String newToken() {
        byte[] b = new byte[24];
        random.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }
}
