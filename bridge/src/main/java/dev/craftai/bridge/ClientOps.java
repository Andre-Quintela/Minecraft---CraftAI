package dev.craftai.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.Methods;
import dev.craftai.protocol.RpcEndpoint;
import dev.craftai.protocol.RpcException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Operações do cliente físico (vault: EP-07). Rodam na render thread. Só carregada no cliente. */
final class ClientOps {
    static final String DEFAULT_WORLD = "craftai-test";
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private record Wait(BooleanSupplier condition, CompletableFuture<Void> future, long deadlineNanos) {}

    private final List<Wait> waits = new ArrayList<>();
    private final GameAccess game;

    ClientOps(GameAccess game) {
        this.game = game;
    }

    void register(RpcEndpoint endpoint) {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tickWaits());
        endpoint.register(Methods.CLIENT_STATE, p -> game.onClient(this::state));
        endpoint.register(Methods.CLIENT_WORLD_OPEN, this::worldOpen);
        endpoint.register(Methods.CLIENT_SCREENSHOT, this::screenshot);
    }

    // ------------------------------------------------------------------ espera por ticks do cliente

    /** Chamar na render thread. Completa quando a condição for verdadeira (avaliada a cada tick do cliente). */
    private CompletableFuture<Void> until(BooleanSupplier condition, long timeoutMs, String what) {
        CompletableFuture<Void> f = new CompletableFuture<>();
        waits.add(new Wait(condition, f, System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)));
        return f.exceptionallyCompose(e -> CompletableFuture.failedFuture(e instanceof RpcException ? e
                : new RpcException(ErrorCode.TIMEOUT, what)));
    }

    private void tickWaits() {
        if (waits.isEmpty()) return;
        long now = System.nanoTime();
        // Itera sobre uma cópia: completar uma espera pode encadear outra (thenCompose) nesta mesma lista.
        for (Wait w : List.copyOf(waits)) {
            boolean done;
            try {
                done = w.condition.getAsBoolean();
            } catch (RuntimeException e) {
                waits.remove(w);
                w.future.completeExceptionally(e);
                continue;
            }
            if (done) {
                waits.remove(w);
                w.future.complete(null);
            } else if (now > w.deadlineNanos) {
                waits.remove(w);
                w.future.completeExceptionally(new java.util.concurrent.TimeoutException());
            }
        }
    }

    /** Espera N ticks do cliente. */
    private CompletableFuture<Void> ticks(int n) {
        int[] left = {n};
        return until(() -> --left[0] <= 0, 60_000, "timeout esperando ticks do cliente");
    }

    // ------------------------------------------------------------------ sincronização do menu (EP-17)

    /**
     * Compara o menu aberto no cliente com o estado do servidor ({@code MenuOps.state}), esperando até {@code timeoutMs}
     * a convergência (os pacotes chegam nos ticks seguintes). Chamar de qualquer thread.
     */
    CompletableFuture<JsonObject> menuSync(JsonObject server, long timeoutMs) {
        return game.onClient(() -> {
            Minecraft mc = Minecraft.getInstance();
            int[] waited = {0};
            JsonArray[] diff = {new JsonArray()};
            return until(() -> {
                diff[0] = menuDiff(mc, server);
                waited[0]++;
                return diff[0].isEmpty();
            }, timeoutMs, "sync").handle((v, e) -> {
                JsonObject o = Json.obj("inSync", diff[0].isEmpty(), "clientTicks", waited[0],
                        "screen", mc.screen == null ? "none" : mc.screen.getClass().getSimpleName());
                if (!diff[0].isEmpty()) {
                    JsonArray first = new JsonArray();
                    for (int i = 0; i < Math.min(20, diff[0].size()); i++) first.add(diff[0].get(i));
                    o.add("differences", first);
                    o.addProperty("differenceCount", diff[0].size());
                }
                return o;
            });
        }).thenCompose(f -> f);
    }

    /** Diferenças cliente × servidor: tipo do menu, slots (o servidor omite slots vazios do jogador), cursor e data slots. */
    private static JsonArray menuDiff(Minecraft mc, JsonObject server) {
        JsonArray out = new JsonArray();
        if (mc.player == null) {
            out.add(Json.obj("what", "player", "server", "presente", "client", "ausente"));
            return out;
        }
        var menu = mc.player.containerMenu;
        String type = MenuOps.menuType(menu);
        if (!type.equals(Json.str(server, "menu", ""))) {
            out.add(Json.obj("what", "menu", "server", Json.str(server, "menu", ""), "client", type));
            return out;
        }
        java.util.Map<Integer, JsonObject> srv = new java.util.HashMap<>();
        for (var e : server.getAsJsonArray("slots")) srv.put(e.getAsJsonObject().get("slot").getAsInt(), e.getAsJsonObject());
        for (var slot : menu.slots) {
            JsonObject sv = srv.get(slot.index);
            String sItem = sv == null ? "minecraft:air" : Json.str(sv, "item", "minecraft:air");
            int sCount = sv == null ? 0 : Json.integer(sv, "count", 0);
            JsonObject cv = MenuOps.stack(slot.getItem());
            if (!sItem.equals(Json.str(cv, "item", "")) || sCount != Json.integer(cv, "count", 0)) {
                out.add(Json.obj("what", "slot " + slot.index, "server", Json.obj("item", sItem, "count", sCount), "client", cv));
            }
        }
        JsonObject carried = MenuOps.stack(menu.getCarried());
        if (!carried.equals(server.getAsJsonObject("carried"))) {
            out.add(Json.obj("what", "carried", "server", server.get("carried"), "client", carried));
        }
        JsonArray data = new JsonArray();
        for (var d : MenuOps.dataSlots(menu)) data.add(d.get());
        if (!data.equals(server.getAsJsonArray("data"))) out.add(Json.obj("what", "data", "server", server.get("data"), "client", data));
        return out;
    }

    // ------------------------------------------------------------------ estado

    private JsonObject state() {
        Minecraft mc = Minecraft.getInstance();
        JsonObject o = Json.obj("screen", mc.screen == null ? "none" : mc.screen.getClass().getSimpleName(),
                "inWorld", inWorld(mc),
                "singleplayer", mc.hasSingleplayerServer());
        if (mc.player != null) {
            o.add("playerPos", Json.pos(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()));
            o.addProperty("yaw", Math.round(mc.player.getYRot()));
            o.addProperty("pitch", Math.round(mc.player.getXRot()));
        }
        if (mc.level != null) {
            o.addProperty("sectionsRendered", mc.levelRenderer.countRenderedSections());
            o.addProperty("allSectionsRendered", mc.levelRenderer.hasRenderedAllSections());
        }
        return o;
    }

    private static boolean inWorld(Minecraft mc) {
        return mc.level != null && mc.player != null && mc.screen == null;
    }

    // ------------------------------------------------------------------ mundo de teste

    /**
     * Cria (ou recria) e entra num mundo singleplayer superflat de teste em {@code run/craftai/client/saves/}.
     * Responde quando o jogador estiver no mundo.
     */
    private CompletableFuture<JsonElement> worldOpen(JsonObject p) {
        String name = Json.str(p, "name", DEFAULT_WORLD);
        if (!name.matches("[A-Za-z0-9_-]{1,40}")) {
            return CompletableFuture.failedFuture(new RpcException(ErrorCode.INVALID_ARGUMENT, "Nome de mundo inválido: " + name));
        }
        boolean reset = Json.bool(p, "reset", true);
        long timeoutMs = Math.max(10_000, Json.integer(p, "timeoutMs", 120_000));
        return game.onClient(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                throw new RpcException(ErrorCode.INVALID_REQUEST,
                        "Já há um mundo aberto no cliente. Use instance_restart para começar de um mundo limpo.");
            }
            Path saveDir = FMLPaths.GAMEDIR.get().resolve("saves").resolve(name);
            if (reset) deleteRecursively(saveDir);
            if (Files.exists(saveDir)) {
                mc.createWorldOpenFlows().openWorld(name, () -> mc.setScreen(new TitleScreen()));
            } else {
                LevelSettings settings = new LevelSettings(name, GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
                WorldOptions options = new WorldOptions(Json.integer(p, "seed", 0), false, false);
                mc.createWorldOpenFlows().createFreshLevel(name, settings, options,
                        WorldPresets::createFlatWorldDimensions, new TitleScreen());
            }
            return until(() -> inWorld(mc), timeoutMs, "O mundo não abriu em " + timeoutMs / 1000 + " s.")
                    .thenCompose(v -> ticks(20))
                    .thenApply(v -> (JsonElement) Json.obj("world", name, "created", reset || !Files.exists(saveDir),
                            "state", state()));
        }).thenCompose(f -> f);
    }

    private static void deleteRecursively(Path dir) {
        if (!Files.exists(dir)) return;
        try (var walk = Files.walk(dir)) {
            for (Path f : walk.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        } catch (IOException e) {
            throw new RpcException(ErrorCode.INTERNAL_ERROR, "Não foi possível apagar " + dir + ": " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ screenshot

    /**
     * Posiciona a câmera (opcional: {@code from} + {@code lookAt}), espera os chunks renderizarem, oculta o HUD e captura.
     * O PNG vai para {@code run/craftai/evidence/screenshots/}.
     */
    private CompletableFuture<JsonElement> screenshot(JsonObject p) {
        int[] from = Json.pos(p, "from");
        int[] lookAt = Json.pos(p, "lookAt");
        boolean gui = Json.bool(p, "gui", false);
        boolean hideHud = Json.bool(p, "hideHud", !gui);
        int maxWidth = Math.max(160, Json.integer(p, "maxWidth", 1280));
        long renderTimeoutMs = Math.max(500, Json.integer(p, "renderTimeoutMs", 8_000));
        return game.onClient(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (gui) {
                // Captura da tela aberta (GUI): sem mover a câmera nem ocultar a interface.
                if (mc.player == null || mc.screen == null) {
                    throw new RpcException(ErrorCode.NOT_READY, "Nenhuma tela aberta no cliente. Abra uma com gui_open {as: player}.");
                }
                return ticks(3).thenCompose(v -> capture(mc, maxWidth));
            }
            if (!inWorld(mc)) {
                throw new RpcException(ErrorCode.NOT_READY, "Nenhum mundo aberto no cliente (ou há uma tela aberta). Use world_open.");
            }
            CompletableFuture<Void> positioned = CompletableFuture.completedFuture(null);
            if (from != null) positioned = moveCamera(mc, from, lookAt);
            return positioned
                    .thenCompose(v -> ticks(3))
                    .thenCompose(v -> until(() -> mc.levelRenderer.hasRenderedAllSections(), renderTimeoutMs, "render")
                            .exceptionally(e -> null)) // captura mesmo se algum chunk ainda não renderizou
                    .thenCompose(v -> {
                        boolean previous = mc.options.hideGui;
                        mc.options.hideGui = hideHud;
                        return ticks(2).thenCompose(x -> capture(mc, maxWidth))
                                .whenComplete((r, e) -> mc.options.hideGui = previous);
                    });
        }).thenCompose(f -> f);
    }

    private CompletableFuture<Void> moveCamera(Minecraft mc, int[] from, int[] lookAt) {
        double x = from[0] + 0.5;
        double y = from[1];
        double z = from[2] + 0.5;
        float yaw = mc.player.getYRot();
        float pitch = mc.player.getXRot();
        if (lookAt != null) {
            double eyeY = y + mc.player.getEyeHeight();
            double dx = lookAt[0] + 0.5 - x;
            double dy = lookAt[1] + 0.5 - eyeY;
            double dz = lookAt[2] + 0.5 - z;
            yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        }
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            return CompletableFuture.failedFuture(new RpcException(ErrorCode.NOT_READY, "Câmera posicionável só em singleplayer."));
        }
        java.util.UUID id = mc.player.getUUID();
        float fYaw = yaw;
        float fPitch = pitch;
        CompletableFuture<Void> done = new CompletableFuture<>();
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp == null) {
                done.completeExceptionally(new RpcException(ErrorCode.NOT_READY, "Jogador não encontrado no servidor integrado."));
                return;
            }
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(sp.level(), x, y, z, Set.of(), fYaw, fPitch, true);
            done.complete(null);
        });
        return done.thenCompose(v -> {
            CompletableFuture<Void> onClient = new CompletableFuture<>();
            mc.execute(() -> until(() -> mc.player != null
                            && Math.abs(mc.player.getX() - x) < 0.01 && Math.abs(mc.player.getZ() - z) < 0.01,
                    5_000, "A câmera não chegou à posição pedida.")
                    .whenComplete((r, e) -> {
                        if (e != null) onClient.completeExceptionally(e);
                        else onClient.complete(null);
                    }));
            return onClient;
        });
    }

    private CompletableFuture<JsonElement> capture(Minecraft mc, int maxWidth) {
        var target = mc.getMainRenderTarget();
        int factor = 1;
        while (target.width / factor > maxWidth && factor < 8) factor++;
        while (factor > 1 && (target.width % factor != 0 || target.height % factor != 0)) factor--;
        Path dir = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize().getParent().resolve("evidence").resolve("screenshots");
        Path file = dir.resolve("shot-" + LocalDateTime.now().format(TS) + ".png");
        CompletableFuture<JsonElement> result = new CompletableFuture<>();
        int f = factor;
        Screenshot.takeScreenshot(target, factor, (NativeImage image) -> {
            try (image) {
                Files.createDirectories(dir);
                image.writeToFile(file);
                result.complete(Json.obj("path", file.toString(), "width", image.getWidth(), "height", image.getHeight(),
                        "downscale", f, "state", state()));
            } catch (IOException | RuntimeException e) {
                result.completeExceptionally(new RpcException(ErrorCode.INTERNAL_ERROR, "Falha ao salvar screenshot: " + e));
            }
        });
        return result;
    }
}
