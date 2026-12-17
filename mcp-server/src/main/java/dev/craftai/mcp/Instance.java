package dev.craftai.mcp;

import com.google.gson.JsonObject;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Uma instância do jogo controlada pelo CraftAI (vault: Ciclo de Vida de Instâncias). */
final class Instance {

    enum Type {
        CLIENT("runCraftaiClient"), SERVER("runCraftaiServer");

        final String task;

        Type(String task) {
            this.task = task;
        }

        String wire() {
            return name().toLowerCase();
        }

        static Type parse(String value) {
            return switch (value == null ? "client" : value.toLowerCase()) {
                case "client", "persistent-client" -> CLIENT;
                case "server", "ephemeral-server" -> SERVER;
                default -> throw new IllegalArgumentException("Tipo de instância inválido: " + value + " (use client ou server)");
            };
        }
    }

    enum State { BUILDING_AND_LAUNCHING, READY, IN_WORLD, STOPPING, STOPPED, CRASHED, FAILED }

    private static final int MAX_LINES = 4000;

    final String id;
    final Type type;
    final String token;
    final Instant startedAt = Instant.now();
    final CompletableFuture<Void> ready = new CompletableFuture<>();
    volatile Process process;
    volatile State state = State.BUILDING_AND_LAUNCHING;
    volatile BridgeServer.BridgeConnection connection;
    volatile JsonObject info;
    volatile boolean stopRequested;
    volatile String failureSummary;
    volatile String crashReportPath;
    volatile Instant readyAt;
    private final Deque<String> output = new ArrayDeque<>();

    /** Propriedades JVM extras (-D) desta instância; reaplicadas em restart. */
    java.util.Map<String, String> systemProperties = java.util.Map.of();
    /** Servidor: apaga o mundo de teste antes de lançar (mundo efêmero). */
    boolean resetWorld = true;

    Instance(String id, Type type, String token) {
        this.id = id;
        this.type = type;
        this.token = token;
    }

    synchronized void appendOutput(String line) {
        output.addLast(line);
        while (output.size() > MAX_LINES) output.removeFirst();
    }

    synchronized List<String> outputSnapshot() {
        return new ArrayList<>(output);
    }

    long gamePid() {
        return info != null && info.has("pid") ? info.get("pid").getAsLong() : -1;
    }
}
