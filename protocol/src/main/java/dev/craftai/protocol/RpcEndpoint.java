package dev.craftai.protocol;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Ponta JSON-RPC 2.0 bidirecional e independente de transporte.
 * Usada tanto pelo servidor MCP quanto pela ponte dentro do jogo.
 * O transporte entrega mensagens completas em {@link #receive(String)} e envia via o {@code sender}.
 */
public final class RpcEndpoint {

    /** Trata uma requisição. Pode completar de forma assíncrona (ex.: após rodar na thread do jogo). */
    @FunctionalInterface
    public interface Handler {
        CompletableFuture<JsonElement> handle(JsonObject params) throws Exception;
    }

    private final Consumer<String> sender;
    private final Map<String, Handler> handlers = new ConcurrentHashMap<>();
    private final Map<Long, CompletableFuture<JsonElement>> pending = new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);
    private volatile BiConsumer<String, JsonObject> notificationHandler = (m, p) -> {};
    private volatile boolean closed;

    public RpcEndpoint(Consumer<String> sender) {
        this.sender = sender;
    }

    public void register(String method, Handler handler) {
        handlers.put(method, handler);
    }

    public void onNotification(BiConsumer<String, JsonObject> handler) {
        this.notificationHandler = handler;
    }

    /** Envia uma requisição; o futuro falha com {@link RpcException} (inclusive TIMEOUT e DISCONNECTED). */
    public CompletableFuture<JsonElement> request(String method, JsonObject params, Duration timeout) {
        if (closed) {
            return CompletableFuture.failedFuture(new RpcException(ErrorCode.DISCONNECTED, "Conexão encerrada"));
        }
        long id = nextId.getAndIncrement();
        CompletableFuture<JsonElement> future = new CompletableFuture<>();
        pending.put(id, future);
        JsonObject msg = new JsonObject();
        msg.addProperty("jsonrpc", "2.0");
        msg.addProperty("id", id);
        msg.addProperty("method", method);
        msg.add("params", params == null ? new JsonObject() : params);
        try {
            sender.accept(msg.toString());
        } catch (RuntimeException e) {
            pending.remove(id);
            return CompletableFuture.failedFuture(new RpcException(ErrorCode.DISCONNECTED, "Falha ao enviar: " + e.getMessage(), e));
        }
        return future
                .orTimeout(timeout.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS)
                .whenComplete((r, t) -> pending.remove(id))
                .exceptionallyCompose(t -> {
                    Throwable cause = unwrap(t);
                    if (cause instanceof TimeoutException) {
                        return CompletableFuture.failedFuture(new RpcException(ErrorCode.TIMEOUT,
                                "Sem resposta para '" + method + "' em " + timeout.toMillis() + " ms"));
                    }
                    return CompletableFuture.failedFuture(cause);
                });
    }

    /** Envia uma notificação (sem resposta). Ignora silenciosamente se a conexão estiver fechada. */
    public void notify(String method, JsonObject params) {
        if (closed) return;
        JsonObject msg = new JsonObject();
        msg.addProperty("jsonrpc", "2.0");
        msg.addProperty("method", method);
        msg.add("params", params == null ? new JsonObject() : params);
        try {
            sender.accept(msg.toString());
        } catch (RuntimeException ignored) {
            // transporte já caiu; o encerramento é tratado por close()
        }
    }

    /** Processa uma mensagem recebida do transporte. */
    public void receive(String text) {
        JsonObject msg;
        try {
            JsonElement parsed = JsonParser.parseString(text);
            if (!parsed.isJsonObject()) {
                sendError(JsonNull.INSTANCE, ErrorCode.INVALID_REQUEST, "Mensagem deve ser um objeto JSON");
                return;
            }
            msg = parsed.getAsJsonObject();
        } catch (JsonParseException e) {
            sendError(JsonNull.INSTANCE, ErrorCode.PARSE_ERROR, "JSON inválido: " + e.getMessage());
            return;
        }

        if (msg.has("method")) {
            String method = msg.get("method").getAsString();
            JsonObject params = msg.has("params") && msg.get("params").isJsonObject()
                    ? msg.getAsJsonObject("params") : new JsonObject();
            if (msg.has("id") && !msg.get("id").isJsonNull()) {
                handleRequest(msg.get("id"), method, params);
            } else {
                try {
                    notificationHandler.accept(method, params);
                } catch (RuntimeException ignored) {
                    // notificações não têm canal de erro
                }
            }
        } else if (msg.has("id")) {
            handleResponse(msg);
        }
    }

    private void handleRequest(JsonElement id, String method, JsonObject params) {
        Handler handler = handlers.get(method);
        if (handler == null) {
            sendError(id, ErrorCode.METHOD_NOT_FOUND, "Método desconhecido: " + method);
            return;
        }
        CompletableFuture<JsonElement> result;
        try {
            result = handler.handle(params);
        } catch (Exception e) {
            result = CompletableFuture.failedFuture(e);
        }
        result.whenComplete((value, error) -> {
            if (error == null) {
                JsonObject resp = new JsonObject();
                resp.addProperty("jsonrpc", "2.0");
                resp.add("id", id);
                resp.add("result", value == null ? JsonNull.INSTANCE : value);
                safeSend(resp.toString());
            } else {
                Throwable cause = unwrap(error);
                if (cause instanceof RpcException rpc) {
                    sendError(id, rpc.code(), rpc.getMessage());
                } else {
                    sendError(id, ErrorCode.INTERNAL_ERROR, cause.getClass().getSimpleName() + ": " + cause.getMessage());
                }
            }
        });
    }

    private void handleResponse(JsonObject msg) {
        long id;
        try {
            id = msg.get("id").getAsLong();
        } catch (RuntimeException e) {
            return;
        }
        CompletableFuture<JsonElement> future = pending.remove(id);
        if (future == null) return;
        if (msg.has("error") && msg.get("error").isJsonObject()) {
            JsonObject err = msg.getAsJsonObject("error");
            ErrorCode code = ErrorCode.fromCode(err.has("code") ? err.get("code").getAsInt() : ErrorCode.INTERNAL_ERROR.code());
            String message = err.has("message") ? err.get("message").getAsString() : "Erro sem mensagem";
            future.completeExceptionally(new RpcException(code, message));
        } else {
            future.complete(msg.has("result") ? msg.get("result") : JsonNull.INSTANCE);
        }
    }

    private void sendError(JsonElement id, ErrorCode code, String message) {
        JsonObject err = new JsonObject();
        err.addProperty("code", code.code());
        err.addProperty("message", message);
        JsonObject resp = new JsonObject();
        resp.addProperty("jsonrpc", "2.0");
        resp.add("id", id);
        resp.add("error", err);
        safeSend(resp.toString());
    }

    private void safeSend(String text) {
        if (closed) return;
        try {
            sender.accept(text);
        } catch (RuntimeException ignored) {
            // conexão caiu durante a resposta
        }
    }

    /** Encerra a ponta e falha todas as requisições pendentes com DISCONNECTED. */
    public void close(String reason) {
        closed = true;
        RpcException ex = new RpcException(ErrorCode.DISCONNECTED, reason);
        pending.values().forEach(f -> f.completeExceptionally(ex));
        pending.clear();
    }

    public boolean isClosed() {
        return closed;
    }

    private static Throwable unwrap(Throwable t) {
        while (t instanceof CompletionException && t.getCause() != null) {
            t = t.getCause();
        }
        return t;
    }
}
