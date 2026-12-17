package dev.craftai.bridge;

import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.RpcException;
import net.minecraft.server.MinecraftServer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Acesso às threads do jogo. Toda operação de mundo roda na server thread; operações de cliente,
 * na render thread (vault: Protocolo da Ponte, "Convenções").
 */
public abstract class GameAccess {

    static GameAccess forCurrentDist() {
        return FMLEnvironment.getDist() == Dist.CLIENT ? ClientAccess.create() : new GameAccess() {
            @Override
            public String dist() { return "server"; }

            @Override
            public void stopGame() {
                MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
                if (server != null) server.halt(false);
                else System.exit(0);
            }
        };
    }

    public abstract String dist();

    /** Registra métodos específicos do lado físico. No servidor dedicado, os de cliente respondem com erro claro. */
    void registerSideOps(dev.craftai.protocol.RpcEndpoint endpoint) {
        for (String m : dev.craftai.protocol.Methods.CLIENT_METHODS) {
            endpoint.register(m, p -> CompletableFuture.failedFuture(new RpcException(ErrorCode.NOT_READY,
                    "Operação de cliente indisponível: esta instância é um servidor dedicado. Use instance_start com type=client.")));
        }
    }

    /** Encerra o jogo de forma graciosa. */
    public abstract void stopGame();

    /** Executa na server thread do servidor lógico atual (integrado ou dedicado). */
    public <T> CompletableFuture<T> onServer(Function<MinecraftServer, T> action) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return CompletableFuture.failedFuture(new RpcException(ErrorCode.NOT_READY,
                    "Nenhum mundo carregado. Abra um mundo de teste antes desta operação."));
        }
        return CompletableFuture.supplyAsync(() -> action.apply(server), server);
    }

    public boolean worldLoaded() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server != null && server.isRunning();
    }

    /** Compara o menu aberto no cliente com o estado do servidor (EP-17). Só no cliente. */
    public CompletableFuture<com.google.gson.JsonObject> clientMenuSync(com.google.gson.JsonObject serverState, long timeoutMs) {
        return CompletableFuture.failedFuture(new RpcException(ErrorCode.NOT_READY,
                "Comparação com o cliente indisponível: esta instância é um servidor dedicado."));
    }

    /** Executa na render thread (somente no cliente). */
    public <T> CompletableFuture<T> onClient(Supplier<T> action) {
        return CompletableFuture.failedFuture(new RpcException(ErrorCode.NOT_READY,
                "Operação de cliente indisponível: esta instância é um servidor dedicado."));
    }
}
