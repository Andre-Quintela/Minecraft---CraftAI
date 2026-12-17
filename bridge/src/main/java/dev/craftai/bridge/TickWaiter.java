package dev.craftai.bridge;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Esperas avaliadas ao fim de cada tick do servidor (na server thread). */
final class TickWaiter {
    private record Wait(BooleanSupplier condition, CompletableFuture<Void> future) {}

    private static final List<Wait> WAITS = new ArrayList<>();

    private TickWaiter() {}

    /** Deve ser chamado na server thread. */
    static CompletableFuture<Void> until(BooleanSupplier condition) {
        CompletableFuture<Void> f = new CompletableFuture<>();
        if (condition.getAsBoolean()) {
            f.complete(null);
        } else {
            WAITS.add(new Wait(condition, f));
        }
        return f;
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (WAITS.isEmpty()) return;
        // Itera sobre uma cópia: completar uma espera pode encadear outra nesta mesma lista.
        for (Wait w : List.copyOf(WAITS)) {
            if (w.future.isDone()) {
                WAITS.remove(w);
                continue;
            }
            try {
                if (w.condition.getAsBoolean()) {
                    WAITS.remove(w);
                    w.future.complete(null);
                }
            } catch (RuntimeException e) {
                WAITS.remove(w);
                w.future.completeExceptionally(e);
            }
        }
    }

    static void cancelAll(Throwable reason) {
        List<Wait> copy = List.copyOf(WAITS);
        WAITS.clear();
        copy.forEach(w -> w.future.completeExceptionally(reason));
    }
}
