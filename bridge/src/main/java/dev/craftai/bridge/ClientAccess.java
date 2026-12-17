package dev.craftai.bridge;

import net.minecraft.client.Minecraft;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Implementação de {@link GameAccess} para o cliente físico. Só é carregada no cliente. */
final class ClientAccess extends GameAccess {

    static GameAccess create() {
        return new ClientAccess();
    }

    @Override
    public String dist() {
        return "client";
    }

    @Override
    public void stopGame() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(mc::stop);
    }

    @Override
    void registerSideOps(dev.craftai.protocol.RpcEndpoint endpoint) {
        new ClientOps(this).register(endpoint);
    }

    @Override
    public <T> CompletableFuture<T> onClient(Supplier<T> action) {
        return CompletableFuture.supplyAsync(action, Minecraft.getInstance());
    }
}
