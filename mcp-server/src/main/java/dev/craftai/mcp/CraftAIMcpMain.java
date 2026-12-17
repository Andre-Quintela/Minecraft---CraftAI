package dev.craftai.mcp;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;

/**
 * Servidor MCP do CraftAI (stdio). Persistente: sobrevive a reinícios do jogo (ADR-004).
 *
 * <pre>java -jar craftai-mcp.jar --project-dir &lt;raiz do build&gt; --module :meu-mod</pre>
 */
public final class CraftAIMcpMain {

    public static final String VERSION = "0.1.0";

    private static final String INSTRUCTIONS = """
            CraftAI: QA automatizado para mods NeoForge. Controla instâncias do Minecraft com o mod do projeto.
            Fluxo: instance_start (compila e lança; erros de compilação voltam como BUILD_FAILED com arquivo:linha) ->
            use as ferramentas de inspeção/ação -> instance_restart após mudanças de código que exigem reinício.
            Fatos observados pelo CraftAI são determinísticos; diferencie-os de hipóteses ao relatar.
            """;

    public static void main(String[] args) throws Exception {
        // stdout é o canal MCP (sempre UTF-8, independente do code page do Windows); todo log vai para stderr.
        java.io.PrintStream mcpOut = new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true,
                java.nio.charset.StandardCharsets.UTF_8);
        System.setErr(new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.err), true,
                java.nio.charset.StandardCharsets.UTF_8));
        System.setOut(System.err); // nada além do protocolo MCP pode ir para o stdout real
        System.setProperty("org.slf4j.simpleLogger.logFile", "System.err");
        System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "info");
        System.setProperty("org.slf4j.simpleLogger.showDateTime", "true");
        Logger log = LoggerFactory.getLogger(CraftAIMcpMain.class);

        McpConfig config;
        try {
            config = McpConfig.fromArgs(args);
        } catch (IllegalArgumentException e) {
            System.err.println("[CraftAI] " + e.getMessage());
            System.exit(2);
            return;
        }

        InstanceManager instances = new InstanceManager(config);
        BridgeServer bridge = new BridgeServer(instances);
        instances.attach(bridge);
        bridge.startAndWait();

        String session = "s-" + UUID.randomUUID().toString().substring(0, 8);
        AuditLog audit = new AuditLog(config.craftaiDir().resolve("audit"), session);
        Tools tools = new Tools(instances, audit, config);

        StdioServerTransportProvider transport = new StdioServerTransportProvider(McpJsonDefaults.getMapper(), exitOnEof(System.in, log), mcpOut);
        McpSyncServer server = McpServer.sync(transport)
                .serverInfo("craftai", VERSION)
                .instructions(INSTRUCTIONS)
                .requestTimeout(Duration.ofMinutes(30))
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).resources(false, false).build())
                .tools(tools.all())
                .resources(tools.resources())
                .build();

        log.info("CraftAI MCP {} pronto. Projeto: {} módulo: '{}' ponte: {} sessão: {}",
                VERSION, config.projectDir(), config.module(), bridge.url(), session);

        CountDownLatch done = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            instances.shutdown();
            server.close();
            try {
                bridge.stop(1000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            done.countDown();
        }, "craftai-shutdown"));
        done.await();
    }

    /**
     * O cliente MCP fechou o stdin: encerra o processo (o shutdown hook derruba a instância do jogo).
     * Sem isto o servidor ficaria órfão quando o agente fecha.
     */
    private static java.io.InputStream exitOnEof(java.io.InputStream in, Logger log) {
        return new java.io.FilterInputStream(in) {
            private void eof() {
                log.info("stdin encerrado pelo cliente MCP; desligando.");
                Thread t = new Thread(() -> System.exit(0), "craftai-exit");
                t.setDaemon(true);
                t.start();
            }

            @Override
            public int read() throws java.io.IOException {
                int r = super.read();
                if (r < 0) eof();
                return r;
            }

            @Override
            public int read(byte[] b, int off, int len) throws java.io.IOException {
                int r = super.read(b, off, len);
                if (r < 0) eof();
                return r;
            }
        };
    }

    private CraftAIMcpMain() {}
}
