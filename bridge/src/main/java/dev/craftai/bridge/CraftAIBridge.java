package dev.craftai.bridge;

import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.RpcException;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import com.mojang.logging.LogUtils;
import dev.craftai.protocol.GameState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;

/**
 * Ponto de entrada da ponte. Só se ativa quando a instância foi lançada pelo CraftAI
 * (propriedades {@code craftai.url}/{@code craftai.token}) e fora de produção (ADR-019, ameaça T2).
 */
@Mod(CraftAIBridge.MODID)
public class CraftAIBridge {
    public static final String MODID = "craftai_bridge";
    static final Logger LOGGER = LogUtils.getLogger();

    private static BridgeService service;

    public CraftAIBridge(IEventBus modBus) {
        if (FMLEnvironment.isProduction()) {
            LOGGER.warn("[CraftAI] Ponte recusada: ambiente de produção detectado. A ponte só funciona em desenvolvimento.");
            return;
        }
        // Sempre em desenvolvimento (inclusive no servidor de GameTest do CI, sem MCP): cenários e captura de log.
        LogCapture.install(() -> {
            var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            return server == null ? -1 : server.overworld().getGameTime();
        });
        ScenarioTests.init(modBus);
        // Inspetores semânticos registrados pelos mods por IMC (EP-19).
        modBus.addListener(net.neoforged.fml.event.lifecycle.InterModProcessEvent.class, Inspectors::process);
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> {
            ArenaCapture.loadFromDisk(e.getServer());
            ScenarioTests.ensureArenaTemplates(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, TickWaiter::onServerTick);
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e ->
                TickWaiter.cancelAll(new RpcException(ErrorCode.NOT_READY, "Mundo descarregado durante a espera.")));

        BridgeConfig config = BridgeConfig.fromSystemProperties();
        if (config == null) {
            LOGGER.info("[CraftAI] Ponte inativa: instância não foi lançada pelo CraftAI.");
            return;
        }
        service = new BridgeService(config, GameAccess.forCurrentDist());
        modBus.addListener(FMLLoadCompleteEvent.class, e -> service.connect());
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> service.state(GameState.WORLD_LOADED));
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> service.state(GameState.WORLD_UNLOADED));
        NeoForge.EVENT_BUS.addListener(GameShuttingDownEvent.class, e -> service.shutdown());
    }

    /** Serviço ativo, ou {@code null} se a ponte estiver inativa. */
    public static BridgeService service() {
        return service;
    }
}
