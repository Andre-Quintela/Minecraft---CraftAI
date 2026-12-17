package dev.craftai.gradle;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Registro reprodutível de uma regressão (HS-14.5, vault: Auditoria e Reprodutibilidade):
 * {@code build/craftai/runs/<runId>/run.json} + cópia dos cenários compilados usados + relatórios.
 * {@code -Pcraftai.replay=<runId>} reexecuta com os mesmos cenários e parâmetros sobre o código atual do mod.
 */
final class RunRecord {
    static final String RUNS_DIR = "craftai/runs";
    static final String RUN_FILE = "run.json";
    static final String SCENARIOS = "scenarios";
    static final int KEEP = 20;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private RunRecord() {}

    /** Lê o run.json de uma execução anterior (falha com mensagem útil se não existir). */
    static JsonObject load(File runsDir, String runId) {
        File f = new File(new File(runsDir, runId), RUN_FILE);
        if (!f.isFile()) {
            String[] known = runsDir.list();
            throw new IllegalArgumentException("Execução '" + runId + "' não encontrada em " + runsDir
                    + (known == null || known.length == 0 ? " (nenhuma execução registrada)." : ". Disponíveis: " + String.join(", ", sorted(known))));
        }
        try {
            return JsonParser.parseString(Files.readString(f.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static File scenariosOf(File runsDir, String runId) {
        return new File(new File(runsDir, runId), SCENARIOS);
    }

    /**
     * Grava o registro da execução que acabou de terminar.
     *
     * @return diretório da execução
     */
    static File write(File runsDir, File scenarioDir, File reportDir, Map<String, String> parameters, Map<String, String> jvmProps,
                      Map<String, String> environment, List<JsonObject> reports) throws IOException {
        String runId = ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        File dir = new File(runsDir, runId);
        for (int i = 2; dir.exists(); i++) dir = new File(runsDir, runId + "-" + i);
        runId = dir.getName();
        Files.createDirectories(dir.toPath());

        JsonArray scenarios = new JsonArray();
        if (scenarioDir != null && scenarioDir.isDirectory()) {
            Path src = scenarioDir.toPath();
            Path dst = new File(dir, SCENARIOS).toPath();
            try (Stream<Path> s = Files.walk(src)) {
                for (Path p : (Iterable<Path>) s.sorted()::iterator) {
                    Path target = dst.resolve(src.relativize(p).toString());
                    if (Files.isDirectory(p)) {
                        Files.createDirectories(target);
                    } else {
                        Files.copy(p, target, StandardCopyOption.REPLACE_EXISTING);
                        if (p.toString().endsWith(".json")) scenarios.add(src.relativize(p).toString().replace('\\', '/'));
                    }
                }
            }
        }
        for (String name : List.of("report.html", "junit.xml")) {
            File f = new File(reportDir, name);
            if (f.isFile()) Files.copy(f.toPath(), new File(dir, name).toPath(), StandardCopyOption.REPLACE_EXISTING);
        }

        JsonObject run = new JsonObject();
        run.addProperty("runId", runId);
        run.addProperty("finishedAt", ZonedDateTime.now().toString());
        JsonObject env = new JsonObject();
        environment.forEach(env::addProperty);
        run.add("environment", env);
        JsonObject params = new JsonObject();
        parameters.forEach((k, v) -> {
            if (v != null && !v.isBlank()) params.addProperty(k, v);
        });
        JsonObject props = new JsonObject();
        jvmProps.forEach(props::addProperty);
        params.add("jvmProps", props);
        run.add("parameters", params);
        run.add("scenarioFiles", scenarios);
        long failed = reports.stream().filter(r -> !"passed".equals(r.has("status") ? r.get("status").getAsString() : "")).count();
        JsonObject results = new JsonObject();
        results.addProperty("executions", reports.size());
        results.addProperty("failed", failed);
        JsonArray failures = new JsonArray();
        for (JsonObject r : reports) {
            if ("passed".equals(r.has("status") ? r.get("status").getAsString() : "")) continue;
            JsonObject f = new JsonObject();
            f.add("id", r.get("id"));
            f.add("status", r.get("status"));
            f.add("message", r.get("message"));
            failures.add(f);
        }
        results.add("failures", failures);
        run.add("results", results);
        run.addProperty("replay", "./gradlew craftaiTest -Pcraftai.replay=" + runId);
        Files.writeString(new File(dir, RUN_FILE).toPath(), GSON.toJson(run) + "\n", StandardCharsets.UTF_8);
        prune(runsDir);
        return dir;
    }

    /** Mantém só as {@value #KEEP} execuções mais recentes (os ids ordenam por data). */
    private static void prune(File runsDir) throws IOException {
        String[] all = runsDir.list();
        if (all == null || all.length <= KEEP) return;
        List<String> ids = new ArrayList<>(List.of(sorted(all)));
        for (String id : ids.subList(0, ids.size() - KEEP)) {
            try (Stream<Path> s = Files.walk(new File(runsDir, id).toPath())) {
                for (Path p : (Iterable<Path>) s.sorted(Comparator.reverseOrder())::iterator) Files.deleteIfExists(p);
            }
        }
    }

    private static String[] sorted(String[] a) {
        String[] c = a.clone();
        java.util.Arrays.sort(c);
        return c;
    }

    /** Commit atual lido de .git (sem processo externo); null fora de um repositório git. */
    static String gitCommit(File root) {
        try {
            File git = new File(root, ".git");
            if (!git.isDirectory()) return null;
            String head = Files.readString(new File(git, "HEAD").toPath()).trim();
            if (!head.startsWith("ref: ")) return head;
            String ref = head.substring(5);
            File loose = new File(git, ref);
            if (loose.isFile()) return Files.readString(loose.toPath()).trim();
            File packed = new File(git, "packed-refs");
            if (packed.isFile()) {
                for (String line : Files.readAllLines(packed.toPath())) {
                    if (line.endsWith(" " + ref)) return line.substring(0, line.indexOf(' '));
                }
            }
        } catch (IOException e) {
            return null;
        }
        return null;
    }
}
