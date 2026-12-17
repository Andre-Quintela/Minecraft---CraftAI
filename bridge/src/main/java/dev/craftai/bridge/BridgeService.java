package dev.craftai.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.craftai.protocol.GameState;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.Methods;
import dev.craftai.protocol.ProtocolVersion;
import dev.craftai.protocol.RpcEndpoint;
import net.minecraft.SharedConstants;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForgeVersion;
import net.neoforged.neoforgespi.language.IModInfo;

import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Conexão da ponte com o servidor MCP: WebSocket (cliente, do lado do jogo) + JSON-RPC.
 * A ponte não abre porta: ela conecta ao servidor MCP em loopback (detalhe de implementação da ADR-023).
 */
public final class BridgeService {
    private static final Duration HELLO_TIMEOUT = Duration.ofSeconds(15);
    /** Sem o servidor MCP, a instância fica órfã: encerra o jogo após este prazo (ADR-019). */
    private static final long ORPHAN_SHUTDOWN_SECONDS = Long.getLong("craftai.orphanShutdownSeconds", 5);

    private final BridgeConfig config;
    private final GameAccess game;
    private final RpcEndpoint endpoint;
    private volatile WebSocket socket;
    private volatile boolean shuttingDown;
    private CompletableFuture<?> sendChain = CompletableFuture.completedFuture(null);

    BridgeService(BridgeConfig config, GameAccess game) {
        this.config = config;
        this.game = game;
        this.endpoint = new RpcEndpoint(this::send);
        registerHandlers();
    }

    private void registerHandlers() {
        endpoint.register(Methods.PING, p -> CompletableFuture.completedFuture(Json.obj("pong", true)));
        endpoint.register(Methods.GAME_INFO, p -> CompletableFuture.completedFuture(gameInfo()));
        endpoint.register(Methods.GAME_STOP, p -> {
            // Responde antes de encerrar para o MCP não interpretar como crash.
            CompletableFuture.delayedExecutor(200, java.util.concurrent.TimeUnit.MILLISECONDS)
                    .execute(game::stopGame);
            return CompletableFuture.completedFuture(Json.obj("stopping", true));
        });
        new ServerOps(game).register(endpoint);
        game.registerSideOps(endpoint);
    }

    void connect() {
        CraftAIBridge.LOGGER.info("[CraftAI] Conectando ao servidor MCP em {} (instância {})", config.url(), config.instanceId());
        HttpClient.newHttpClient().newWebSocketBuilder()
                .header(ProtocolVersion.TOKEN_HEADER, config.token())
                .connectTimeout(Duration.ofSeconds(10))
                .buildAsync(config.url(), new Listener())
                .thenAccept(ws -> {
                    socket = ws;
                    hello();
                })
                .exceptionally(t -> {
                    CraftAIBridge.LOGGER.error("[CraftAI] Falha ao conectar ao servidor MCP: {}", t.toString());
                    orphaned();
                    return null;
                });
    }

    /** O servidor MCP não está mais acessível: a instância não tem dono e é encerrada. */
    private void orphaned() {
        if (shuttingDown) return;
        CraftAIBridge.LOGGER.warn("[CraftAI] Sem conexão com o servidor MCP; encerrando o jogo em {} s.", ORPHAN_SHUTDOWN_SECONDS);
        CompletableFuture.delayedExecutor(ORPHAN_SHUTDOWN_SECONDS, java.util.concurrent.TimeUnit.SECONDS)
                .execute(() -> {
                    if (!shuttingDown) game.stopGame();
                });
    }

    private void hello() {
        JsonObject params = gameInfo();
        params.addProperty("token", config.token());
        params.addProperty("instance", config.instanceId());
        params.addProperty("state", GameState.READY.wire());
        endpoint.request(Methods.BRIDGE_HELLO, params, HELLO_TIMEOUT)
                .thenAccept(r -> CraftAIBridge.LOGGER.info("[CraftAI] Handshake aceito pelo servidor MCP."))
                .exceptionally(t -> {
                    CraftAIBridge.LOGGER.error("[CraftAI] Handshake recusado: {}", t.getMessage());
                    return null;
                });
    }

    void state(GameState state) {
        endpoint.notify(Methods.EVENT_STATE, Json.obj("state", state.wire(), "worldLoaded", game.worldLoaded()));
    }

    void shutdown() {
        shuttingDown = true;
        state(GameState.STOPPING);
        WebSocket ws = socket;
        if (ws != null) {
            try {
                ws.sendClose(WebSocket.NORMAL_CLOSURE, "shutdown").get(1, java.util.concurrent.TimeUnit.SECONDS);
            } catch (Exception ignored) {
                // o processo está encerrando de qualquer forma
            }
        }
        endpoint.close("Jogo encerrado");
    }

    public GameAccess game() {
        return game;
    }

    public RpcEndpoint endpoint() {
        return endpoint;
    }

    JsonObject gameInfo() {
        JsonArray mods = new JsonArray();
        for (IModInfo mod : ModList.get().getMods()) {
            mods.add(Json.obj("id", mod.getModId(), "version", mod.getVersion().toString(), "name", mod.getDisplayName()));
        }
        return Json.obj(
                "protocolVersion", ProtocolVersion.CURRENT,
                "dist", game.dist(),
                "pid", ProcessHandle.current().pid(),
                "minecraftVersion", SharedConstants.getCurrentVersion().name(),
                "neoforgeVersion", NeoForgeVersion.getVersion(),
                "javaVersion", Runtime.version().toString(),
                "worldLoaded", game.worldLoaded(),
                "mods", mods);
    }

    /** Envios sequenciais: o WebSocket do JDK não aceita um envio antes de o anterior terminar. */
    private synchronized void send(String text) {
        WebSocket ws = socket;
        if (ws == null) throw new IllegalStateException("WebSocket não conectado");
        sendChain = sendChain.handle((v, t) -> null).thenCompose(v -> ws.sendText(text, true));
    }

    private final class Listener implements WebSocket.Listener {
        private final StringBuilder buffer = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                String message = buffer.toString();
                buffer.setLength(0);
                try {
                    endpoint.receive(message);
                } catch (RuntimeException e) {
                    CraftAIBridge.LOGGER.error("[CraftAI] Erro ao processar mensagem", e);
                }
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            CraftAIBridge.LOGGER.warn("[CraftAI] Conexão com o servidor MCP encerrada ({} {})", statusCode, reason);
            endpoint.close("Servidor MCP encerrou a conexão");
            orphaned();
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            CraftAIBridge.LOGGER.error("[CraftAI] Erro na conexão com o servidor MCP: {}", error.toString());
            endpoint.close("Erro de conexão: " + error.getMessage());
            orphaned();
        }
    }

}
