package dev.craftai.mcp;

import com.google.gson.JsonObject;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.Methods;
import dev.craftai.protocol.ProtocolVersion;
import dev.craftai.protocol.RpcEndpoint;
import dev.craftai.protocol.RpcException;
import org.java_websocket.WebSocket;
import org.java_websocket.drafts.Draft;
import org.java_websocket.exceptions.InvalidDataException;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.handshake.ServerHandshakeBuilder;
import org.java_websocket.server.WebSocketServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Servidor WebSocket em loopback ao qual as pontes se conectam (ADR-023, ADR-019).
 * Conexões sem o token da instância esperada são recusadas já no upgrade HTTP.
 */
final class BridgeServer extends WebSocketServer {
    private static final Logger LOG = LoggerFactory.getLogger(BridgeServer.class);

    /** Recebe eventos das conexões de ponte. */
    interface Listener {
        /** Token aceito para novas conexões, ou null se nenhuma instância aguarda conexão. */
        String expectedToken();

        void onHello(BridgeConnection connection, JsonObject info);

        void onState(BridgeConnection connection, JsonObject params);

        void onClose(BridgeConnection connection, String reason);
    }

    private final Listener listener;
    private final Map<WebSocket, BridgeConnection> connections = new ConcurrentHashMap<>();
    private final CountDownLatch started = new CountDownLatch(1);

    BridgeServer(Listener listener) {
        super(new InetSocketAddress("127.0.0.1", 0));
        this.listener = listener;
        setReuseAddr(true);
        setDaemon(true);
    }

    void startAndWait() throws InterruptedException {
        start();
        if (!started.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Servidor da ponte não iniciou");
        }
    }

    String url() {
        return "ws://127.0.0.1:" + getPort() + "/";
    }

    @Override
    public ServerHandshakeBuilder onWebsocketHandshakeReceivedAsServer(WebSocket conn, Draft draft, ClientHandshake request)
            throws InvalidDataException {
        ServerHandshakeBuilder builder = super.onWebsocketHandshakeReceivedAsServer(conn, draft, request);
        String expected = listener.expectedToken();
        String got = request.getFieldValue(ProtocolVersion.TOKEN_HEADER);
        if (expected == null || !constantTimeEquals(expected, got)) {
            LOG.warn("Conexão de ponte recusada: token inválido ou nenhuma instância aguardando");
            throw new InvalidDataException(403, "Token inválido");
        }
        return builder;
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        BridgeConnection bc = new BridgeConnection(conn);
        connections.put(conn, bc);
        bc.endpoint().register(Methods.BRIDGE_HELLO, params -> {
            int version = Json.integer(params, "protocolVersion", -1);
            if (version != ProtocolVersion.CURRENT) {
                throw new RpcException(ErrorCode.PROTOCOL_MISMATCH, "Versão de protocolo da ponte (" + version
                        + ") incompatível com o servidor MCP (" + ProtocolVersion.CURRENT + "). Atualize o CraftAI.");
            }
            if (!constantTimeEquals(listener.expectedToken(), Json.str(params, "token", ""))) {
                throw new RpcException(ErrorCode.UNAUTHORIZED, "Token inválido");
            }
            params.remove("token");
            listener.onHello(bc, params);
            return CompletableFuture.completedFuture(Json.obj("accepted", true));
        });
        bc.endpoint().onNotification((method, params) -> {
            if (Methods.EVENT_STATE.equals(method)) listener.onState(bc, params);
        });
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        BridgeConnection bc = connections.remove(conn);
        if (bc != null) {
            bc.endpoint().close("Ponte desconectada (" + code + " " + reason + ")");
            listener.onClose(bc, reason);
        }
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        BridgeConnection bc = connections.get(conn);
        if (bc != null) bc.endpoint().receive(message);
    }

    @Override
    public void onError(WebSocket conn, Exception ex) {
        LOG.error("Erro no servidor da ponte", ex);
    }

    @Override
    public void onStart() {
        started.countDown();
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return java.security.MessageDigest.isEqual(a.getBytes(), b.getBytes());
    }

    /** Uma ponte conectada. */
    static final class BridgeConnection {
        private final WebSocket socket;
        private final RpcEndpoint endpoint;

        BridgeConnection(WebSocket socket) {
            this.socket = socket;
            this.endpoint = new RpcEndpoint(text -> {
                synchronized (socket) {
                    socket.send(text);
                }
            });
        }

        RpcEndpoint endpoint() {
            return endpoint;
        }

        void close() {
            socket.close();
        }
    }
}
