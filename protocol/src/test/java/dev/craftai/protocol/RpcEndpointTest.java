package dev.craftai.protocol;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class RpcEndpointTest {

    /** Duas pontas ligadas diretamente, simulando MCP ↔ ponte. */
    private static RpcEndpoint[] pair() {
        RpcEndpoint[] ends = new RpcEndpoint[2];
        ends[0] = new RpcEndpoint(text -> ends[1].receive(text));
        ends[1] = new RpcEndpoint(text -> ends[0].receive(text));
        return ends;
    }

    @Test
    void requestResponse() throws Exception {
        RpcEndpoint[] e = pair();
        e[1].register("soma", p -> CompletableFuture.completedFuture(
                new JsonPrimitive(p.get("a").getAsInt() + p.get("b").getAsInt())));
        JsonElement r = e[0].request("soma", Json.obj("a", 2, "b", 3), Duration.ofSeconds(1)).get();
        assertEquals(5, r.getAsInt());
    }

    @Test
    void unknownMethodIsMethodNotFound() {
        RpcEndpoint[] e = pair();
        ExecutionException ex = assertThrows(ExecutionException.class,
                () -> e[0].request("nada", null, Duration.ofSeconds(1)).get());
        assertEquals(ErrorCode.METHOD_NOT_FOUND, ((RpcException) ex.getCause()).code());
    }

    @Test
    void handlerRpcExceptionKeepsCode() {
        RpcEndpoint[] e = pair();
        e[1].register("mundo", p -> { throw new RpcException(ErrorCode.NOT_READY, "sem mundo"); });
        ExecutionException ex = assertThrows(ExecutionException.class,
                () -> e[0].request("mundo", null, Duration.ofSeconds(1)).get());
        RpcException rpc = (RpcException) ex.getCause();
        assertEquals(ErrorCode.NOT_READY, rpc.code());
        assertEquals("sem mundo", rpc.getMessage());
    }

    @Test
    void timeoutBecomesTimeoutCode() {
        RpcEndpoint[] e = pair();
        e[1].register("lento", p -> new CompletableFuture<>()); // nunca completa
        ExecutionException ex = assertThrows(ExecutionException.class,
                () -> e[0].request("lento", null, Duration.ofMillis(100)).get());
        assertEquals(ErrorCode.TIMEOUT, ((RpcException) ex.getCause()).code());
    }

    @Test
    void closeFailsPendingWithDisconnected() {
        RpcEndpoint[] e = pair();
        e[1].register("lento", p -> new CompletableFuture<>());
        CompletableFuture<JsonElement> f = e[0].request("lento", null, Duration.ofSeconds(5));
        e[0].close("jogo encerrou");
        ExecutionException ex = assertThrows(ExecutionException.class, f::get);
        assertEquals(ErrorCode.DISCONNECTED, ((RpcException) ex.getCause()).code());
        assertTrue(e[0].isClosed());
    }

    @Test
    void notificationsAreDelivered() {
        RpcEndpoint[] e = pair();
        AtomicReference<String> got = new AtomicReference<>();
        e[0].onNotification((m, p) -> got.set(m + ":" + p.get("state").getAsString()));
        e[1].notify(Methods.EVENT_STATE, Json.obj("state", GameState.WORLD_LOADED.wire()));
        assertEquals("event.state:world_loaded", got.get());
    }

    @Test
    void invalidJsonGetsParseError() {
        AtomicReference<String> sent = new AtomicReference<>();
        RpcEndpoint e = new RpcEndpoint(sent::set);
        e.receive("{nao é json");
        assertTrue(sent.get().contains(String.valueOf(ErrorCode.PARSE_ERROR.code())));
    }
}
