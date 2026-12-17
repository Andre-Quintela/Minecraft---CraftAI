package dev.craftai.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.Methods;
import dev.craftai.protocol.RpcEndpoint;
import dev.craftai.protocol.RpcException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Primitivas de mundo e inspeção executadas no servidor lógico (vault: Catálogo de Ferramentas MCP, F1).
 * Todas rodam na server thread. Respostas compactas (RNF-07).
 */
final class ServerOps {
    static final int MAX_VOLUME = 32_768;
    private static final int NBT_LIMIT = 1_500;
    static final float FAST_TICK_RATE = 10_000f;

    private final GameAccess game;

    ServerOps(GameAccess game) {
        this.game = game;
    }

    void register(RpcEndpoint endpoint) {
        on(endpoint, Methods.WORLD_GET_BLOCKS, this::getBlocks);
        on(endpoint, Methods.WORLD_SET_BLOCKS, this::setBlocks);
        on(endpoint, Methods.WORLD_GET_ENTITIES, this::getEntities);
        on(endpoint, Methods.INSPECT, this::inspect);
        on(endpoint, Methods.ITEMS_INSERT, (s, p) -> moveItems(s, p, true));
        on(endpoint, Methods.ITEMS_EXTRACT, (s, p) -> moveItems(s, p, false));
        on(endpoint, Methods.ENERGY_INSERT, (s, p) -> moveEnergy(s, p, true));
        on(endpoint, Methods.ENERGY_EXTRACT, (s, p) -> moveEnergy(s, p, false));
        on(endpoint, Methods.COMMAND_RUN, this::runCommand);
        on(endpoint, Methods.TIME_CONTROL, this::timeControl);
        endpoint.register(Methods.TIME_WAIT, this::timeWait);
        on(endpoint, Methods.WORLD_CHECK, this::check);
        on(endpoint, Methods.WORLD_SNAPSHOT, this::snapshot);
        on(endpoint, Methods.WORLD_CAPTURE, (server, p) -> ArenaCapture.capture(server, level(server, p), p));
        on(endpoint, Methods.STRUCTURE_LOAD, ArenaCapture::load);
        on(endpoint, Methods.BLOCK_RELOAD, (server, p) -> {
            ServerLevel level = level(server, p);
            BlockPos pos = blockPos(Json.requirePos(p, "pos"));
            requireLoaded(level, pos);
            return reloadBlockEntity(level, pos);
        });
        on(endpoint, Methods.INSPECTOR_ACTION, (server, p) -> {
            ServerLevel level = level(server, p);
            BlockPos pos = blockPos(Json.requirePos(p, "pos"));
            requireLoaded(level, pos);
            return inspectorAction(level, pos, Json.requireStr(p, "action"),
                    p.has("args") && p.get("args").isJsonObject() ? p.getAsJsonObject("args") : null);
        });
        on(endpoint, Methods.MENU_OPEN, (server, p) -> MenuOps.open(level(server, p), p));
        endpoint.register(Methods.MENU_STATE, p -> game.onServer(server -> MenuOps.state(level(server, p), p))
                .thenCompose(st -> {
                    JsonObject o = st.getAsJsonObject();
                    // Jogador real no cliente: compara o menu exibido com o do servidor (EP-17), salvo sync=false.
                    if (!"real".equals(Json.str(o, "player", "")) || !Json.bool(p, "sync", true)) return CompletableFuture.completedFuture(st);
                    return game.clientMenuSync(o, Math.max(50, Json.integer(p, "syncTimeoutMs", 2000)))
                            .thenApply(sync -> {
                                o.add("sync", sync);
                                return (JsonElement) o;
                            });
                }));
        on(endpoint, Methods.MENU_CLICK, (server, p) -> MenuOps.click(level(server, p), p));
        on(endpoint, Methods.MENU_BUTTON, (server, p) -> MenuOps.button(level(server, p), p));
        on(endpoint, Methods.MENU_CLOSE, (server, p) -> MenuOps.close(level(server, p)));
        on(endpoint, Methods.WORLD_DIFF, this::diff);
        endpoint.register(Methods.TIME_WAIT_UNTIL, this::waitUntil);
        endpoint.register(Methods.EVENTS_POLL, p -> CompletableFuture.completedFuture(pollEvents(p)));
        endpoint.register(Methods.SCENARIO_RUN, p -> {
            if (!p.has("scenario") || !p.get("scenario").isJsonObject()) {
                return CompletableFuture.failedFuture(new RpcException(ErrorCode.INVALID_ARGUMENT, "Informe 'scenario' (cenário compilado)."));
            }
            return game.onServer(server -> ScenarioTests.runLive(server, p.getAsJsonObject("scenario"), Json.pos(p, "origin")))
                    .thenCompose(Function.identity());
        });
        endpoint.register(Methods.SCENARIO_LIST, p -> CompletableFuture.completedFuture(
                Json.obj("dir", System.getProperty(ScenarioTests.PROP_DIR, ""), "registered",
                        Json.arr(ScenarioTests.loadedIds().stream().map(com.google.gson.JsonPrimitive::new).toList()))));
        on(endpoint, Methods.PLAYER_USE, this::playerUse);
        on(endpoint, Methods.PLAYER_BREAK, this::playerBreak);
    }

    private interface Op {
        JsonElement apply(MinecraftServer server, JsonObject params);
    }

    private void on(RpcEndpoint endpoint, String method, Op op) {
        endpoint.register(method, params -> game.onServer(server -> op.apply(server, params)));
    }

    // ------------------------------------------------------------------ blocos

    private JsonElement getBlocks(MinecraftServer server, JsonObject p) {
        ServerLevel level = level(server, p);
        Region r = Region.of(p);
        requireLoaded(level, r);
        boolean includeAir = Json.bool(p, "includeAir", false);
        boolean includeNbt = Json.bool(p, "includeNbt", false);
        int limit = Math.max(1, Math.min(1024, Json.integer(p, "limit", 256)));
        JsonArray blocks = new JsonArray();
        int scanned = 0;
        int matched = 0;
        for (BlockPos pos : r.positions()) {
            scanned++;
            BlockState state = level.getBlockState(pos);
            if (!includeAir && state.isAir()) continue;
            matched++;
            if (blocks.size() >= limit) continue;
            JsonObject b = Json.obj("pos", Json.pos(pos.getX(), pos.getY(), pos.getZ()),
                    "block", BlockStateParser.serialize(state));
            BlockEntity be = level.getBlockEntity(pos);
            if (be != null) {
                b.addProperty("blockEntity", String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType())));
                if (includeNbt) b.addProperty("nbt", nbt(be, server));
            }
            blocks.add(b);
        }
        return Json.obj("scanned", scanned, "matched", matched, "returned", blocks.size(),
                "truncated", matched > blocks.size(), "blocks", blocks);
    }

    private JsonElement setBlocks(MinecraftServer server, JsonObject p) {
        ServerLevel level = level(server, p);
        Region r = Region.of(p);
        requireLoaded(level, r);
        BlockStateParser.BlockResult parsed = parseBlock(server, Json.requireStr(p, "block"));
        int changed = 0;
        boolean keepDrops = Json.bool(p, "dropContents", false);
        for (BlockPos pos : r.positions()) {
            if (placeBlock(server, level, pos, parsed, keepDrops)) changed++;
        }
        return Json.obj("block", BlockStateParser.serialize(parsed.blockState()), "positions", r.volume(), "changed", changed);
    }

    static BlockStateParser.BlockResult parseBlock(MinecraftServer server, String spec) {
        try {
            return BlockStateParser.parseForBlock(server.registryAccess().lookupOrThrow(Registries.BLOCK), spec, true);
        } catch (CommandSyntaxException e) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Bloco inválido '" + spec + "': " + e.getMessage());
        }
    }

    /**
     * Coloca o bloco com substituição limpa: descarta o block entity anterior sem derrubar o conteúdo (senão um bloco
     * idêntico manteria o estado antigo e o teste ficaria contaminado). Aplica o NBT, se houver.
     */
    static boolean placeBlock(MinecraftServer server, ServerLevel level, BlockPos pos, BlockStateParser.BlockResult parsed,
                              boolean keepDrops) {
        boolean hadBlockEntity = level.getBlockEntity(pos) != null;
        if (hadBlockEntity) {
            int flags = keepDrops ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
        }
        // A remoção prévia do block entity já conta como mudança (senão trocar uma máquina por ar relataria 0).
        boolean changed = level.setBlock(pos, parsed.blockState(), Block.UPDATE_ALL) || hadBlockEntity;
        if (parsed.nbt() != null) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) {
                throw new RpcException(ErrorCode.INVALID_ARGUMENT, "NBT informado, mas o bloco não tem block entity.");
            }
            CompoundTag tag = parsed.nbt().copy();
            be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), tag));
            be.setChanged();
        }
        return changed;
    }

    // ------------------------------------------------------------------ entidades

    private JsonElement getEntities(MinecraftServer server, JsonObject p) {
        ServerLevel level = level(server, p);
        Region r = Region.of(p);
        requireLoaded(level, r);
        String type = Json.str(p, "type", null);
        int limit = Math.max(1, Math.min(500, Json.integer(p, "limit", 100)));
        AABB box = new AABB(r.min.getX(), r.min.getY(), r.min.getZ(), r.max.getX() + 1, r.max.getY() + 1, r.max.getZ() + 1);
        List<Entity> found = level.getEntities((Entity) null, box, e -> type == null
                || type.equals(String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()))));
        JsonArray out = new JsonArray();
        for (Entity e : found) {
            if (out.size() >= limit) break;
            JsonObject o = Json.obj("uuid", e.getStringUUID(),
                    "type", String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())),
                    "pos", round(e.getX(), e.getY(), e.getZ()));
            if (e.hasCustomName()) o.addProperty("name", e.getName().getString());
            if (e instanceof LivingEntity le) o.addProperty("health", le.getHealth());
            if (e instanceof ItemEntity ie) {
                o.addProperty("item", itemId(ie.getItem().getItem()));
                o.addProperty("count", ie.getItem().getCount());
            }
            out.add(o);
        }
        return Json.obj("matched", found.size(), "returned", out.size(), "entities", out);
    }

    // ------------------------------------------------------------------ inspeção e capabilities

    /** Executa uma ação de inspetor (EP-19) e devolve o resultado e os campos depois dela. */
    static JsonObject inspectorAction(ServerLevel level, BlockPos pos, String action, JsonObject args) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Não há block entity em " + pos.toShortString() + ".");
        JsonElement result = Inspectors.action(be, action, args);
        JsonObject out = Json.obj("action", action, "result", result);
        Inspectors.Inspector in = Inspectors.of(be);
        try {
            out.add("fields", Inspectors.fields(in, be));
        } catch (RuntimeException e) {
            out.addProperty("fieldsError", e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        return out;
    }

    private JsonElement inspect(MinecraftServer server, JsonObject p) {
        ServerLevel level = level(server, p);
        BlockPos pos = blockPos(Json.requirePos(p, "pos"));
        requireLoaded(level, pos);
        Direction side = side(p);
        BlockState state = level.getBlockState(pos);
        JsonObject out = Json.obj("pos", Json.pos(pos.getX(), pos.getY(), pos.getZ()),
                "block", BlockStateParser.serialize(state),
                "side", side == null ? "none" : side.getSerializedName());
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null) {
            out.addProperty("blockEntity", String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType())));
        }
        JsonObject caps = new JsonObject();
        ResourceHandler<ItemResource> items = level.getCapability(Capabilities.Item.BLOCK, pos, side);
        if (items != null) {
            JsonArray slots = new JsonArray();
            for (int i = 0; i < items.size(); i++) {
                ItemResource res = items.getResource(i);
                if (res.isEmpty()) continue;
                slots.add(Json.obj("slot", i, "item", itemId(res.getItem()), "count", items.getAmountAsLong(i)));
            }
            caps.add("items", Json.obj("slots", items.size(), "contents", slots));
        }
        EnergyHandler energy = level.getCapability(Capabilities.Energy.BLOCK, pos, side);
        if (energy != null) {
            caps.add("energy", Json.obj("amount", energy.getAmountAsLong(), "capacity", energy.getCapacityAsLong()));
        }
        ResourceHandler<FluidResource> fluids = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
        if (fluids != null) {
            JsonArray tanks = new JsonArray();
            for (int i = 0; i < fluids.size(); i++) {
                FluidResource res = fluids.getResource(i);
                JsonObject t = Json.obj("tank", i, "amount", fluids.getAmountAsLong(i),
                        "capacity", fluids.getCapacityAsLong(i, res));
                if (!res.isEmpty()) t.addProperty("fluid", String.valueOf(BuiltInRegistries.FLUID.getKey(res.getFluid())));
                tanks.add(t);
            }
            caps.add("fluids", Json.obj("tanks", fluids.size(), "contents", tanks));
        }
        out.add("capabilities", caps);
        JsonObject inspector = Inspectors.describe(be);
        if (inspector != null) out.add("inspector", inspector);
        if (be != null && Json.bool(p, "includeNbt", true)) out.addProperty("nbt", nbt(be, server));
        return out;
    }

    private JsonElement moveItems(MinecraftServer server, JsonObject p, boolean insert) {
        ServerLevel level = level(server, p);
        BlockPos pos = blockPos(Json.requirePos(p, "pos"));
        requireLoaded(level, pos);
        ResourceHandler<ItemResource> items = level.getCapability(Capabilities.Item.BLOCK, pos, side(p));
        if (items == null) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "O bloco em " + pos.toShortString()
                    + " não expõe capability de itens" + sideText(p) + ".");
        }
        int count = Math.max(1, Json.integer(p, "count", 1));
        int slot = Json.integer(p, "slot", -1);
        String itemId = Json.str(p, "item", null);
        ItemResource res;
        if (itemId != null) {
            res = ItemResource.of(item(itemId));
        } else if (!insert && slot >= 0 && slot < items.size()) {
            res = items.getResource(slot);
            if (res.isEmpty()) return Json.obj("moved", 0, "reason", "slot vazio");
        } else {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Informe 'item' (ou 'slot' para extração).");
        }
        if (slot >= items.size()) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Slot " + slot + " inexistente (slots: " + items.size() + ").");
        }
        int moved;
        try (Transaction tx = Transaction.openRoot()) {
            if (insert) {
                moved = slot >= 0 ? items.insert(slot, res, count, tx) : items.insert(res, count, tx);
            } else {
                moved = slot >= 0 ? items.extract(slot, res, count, tx) : items.extract(res, count, tx);
            }
            tx.commit();
        }
        return Json.obj("item", itemId(res.getItem()), "requested", count, "moved", moved);
    }

    private JsonElement moveEnergy(MinecraftServer server, JsonObject p, boolean insert) {
        ServerLevel level = level(server, p);
        BlockPos pos = blockPos(Json.requirePos(p, "pos"));
        requireLoaded(level, pos);
        EnergyHandler energy = level.getCapability(Capabilities.Energy.BLOCK, pos, side(p));
        if (energy == null) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "O bloco em " + pos.toShortString()
                    + " não expõe capability de energia" + sideText(p) + ".");
        }
        int amount = Math.max(1, Json.requireInt(p, "amount"));
        int moved;
        try (Transaction tx = Transaction.openRoot()) {
            moved = insert ? energy.insert(amount, tx) : energy.extract(amount, tx);
            tx.commit();
        }
        return Json.obj("requested", amount, "moved", moved, "amount", energy.getAmountAsLong(),
                "capacity", energy.getCapacityAsLong());
    }

    // ------------------------------------------------------------------ snapshots de região

    record BlockSnap(String state, String nbt) {}

    record Snapshot(String dimension, Region region, long gameTime, java.util.Map<BlockPos, BlockSnap> blocks,
                    java.util.Map<String, Integer> entityCounts) {}

    private final java.util.Map<String, Snapshot> snapshots = new java.util.concurrent.ConcurrentHashMap<>();

    private Snapshot capture(MinecraftServer server, ServerLevel level, Region r, String dim) {
        return capture(level, r, true);
    }

    /** Estado de blocos (com NBT de block entities) e contagem de entidades da região; jogadores opcionais. */
    static Snapshot capture(ServerLevel level, Region r, boolean includePlayers) {
        java.util.Map<BlockPos, BlockSnap> blocks = new java.util.HashMap<>();
        for (BlockPos pos : r.positions()) {
            BlockState st = level.getBlockState(pos);
            BlockEntity be = level.getBlockEntity(pos);
            String nbt = be == null ? null : be.saveWithoutMetadata(level.registryAccess()).toString();
            if (!st.isAir() || be != null) blocks.put(pos.immutable(), new BlockSnap(BlockStateParser.serialize(st), nbt));
        }
        java.util.Map<String, Integer> entities = new java.util.TreeMap<>();
        AABB box = new AABB(r.min.getX(), r.min.getY(), r.min.getZ(), r.max.getX() + 1, r.max.getY() + 1, r.max.getZ() + 1);
        for (Entity e : level.getEntities((Entity) null, box, e -> includePlayers || !(e instanceof net.minecraft.world.entity.player.Player))) {
            String key = String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
            if (e instanceof ItemEntity ie) key += "[" + itemId(ie.getItem().getItem()) + "]";
            entities.merge(key, e instanceof ItemEntity ie ? ie.getItem().getCount() : 1, Integer::sum);
        }
        return new Snapshot(String.valueOf(level.dimension().identifier()), r, level.getGameTime(), blocks, entities);
    }

    private JsonElement snapshot(MinecraftServer server, JsonObject p) {
        ServerLevel level = level(server, p);
        Region r = Region.of(p);
        requireLoaded(level, r);
        String name = Json.str(p, "name", "default");
        Snapshot snap = capture(server, level, r, String.valueOf(level.dimension().identifier()));
        snapshots.put(name, snap);
        return Json.obj("name", name, "positions", r.volume(), "nonAirBlocks", snap.blocks.size(),
                "entities", snap.entityCounts.values().stream().mapToInt(Integer::intValue).sum(), "gameTime", snap.gameTime);
    }

    /** Compara a região do snapshot com o estado atual: blocos alterados, NBT alterado e entidades. */
    private JsonElement diff(MinecraftServer server, JsonObject p) {
        String name = Json.str(p, "name", "default");
        Snapshot before = snapshots.get(name);
        if (before == null) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Snapshot inexistente: " + name + ". Use snapshot_region antes.");
        ServerLevel level = level(server, p);
        Snapshot now = capture(server, level, before.region, before.dimension);
        int limit = Math.max(1, Math.min(500, Json.integer(p, "limit", 100)));
        JsonObject res = Json.obj("name", name, "ticksSinceSnapshot", level.getGameTime() - before.gameTime);
        compare(before, now, limit, BlockPos.ZERO).entrySet().forEach(en -> res.add(en.getKey(), en.getValue()));
        return res;
    }

    /**
     * Diferença entre dois snapshots da mesma região: blocos (estado e chaves de NBT alteradas) e saldo de entidades.
     * Posições relativas a {@code relativeTo} (BlockPos.ZERO = absolutas).
     */
    static JsonObject compare(Snapshot before, Snapshot now, int limit, BlockPos relativeTo) {
        JsonArray changes = new JsonArray();
        int changed = 0;
        java.util.Set<BlockPos> all = new java.util.HashSet<>(before.blocks.keySet());
        all.addAll(now.blocks.keySet());
        List<BlockPos> sorted = new ArrayList<>(all);
        sorted.sort(java.util.Comparator.<BlockPos>comparingInt(b -> b.getY()).thenComparingInt(b -> b.getX()).thenComparingInt(b -> b.getZ()));
        for (BlockPos pos : sorted) {
            BlockSnap a = before.blocks.get(pos);
            BlockSnap b = now.blocks.get(pos);
            String sa = a == null ? "minecraft:air" : a.state;
            String sb = b == null ? "minecraft:air" : b.state;
            String na = a == null ? null : a.nbt;
            String nb = b == null ? null : b.nbt;
            boolean stateChanged = !sa.equals(sb);
            boolean nbtChanged = !java.util.Objects.equals(na, nb);
            if (!stateChanged && !nbtChanged) continue;
            changed++;
            if (changes.size() >= limit) continue;
            JsonObject c = Json.obj("pos", Json.pos(pos.getX() - relativeTo.getX(), pos.getY() - relativeTo.getY(), pos.getZ() - relativeTo.getZ()));
            if (stateChanged) {
                c.addProperty("before", sa);
                c.addProperty("after", sb);
            } else {
                c.addProperty("block", sb);
            }
            if (nbtChanged && na != null && nb != null) c.add("nbt", nbtDiff(na, nb));
            changes.add(c);
        }
        JsonObject entities = new JsonObject();
        java.util.Set<String> keys = new java.util.TreeSet<>(before.entityCounts.keySet());
        keys.addAll(now.entityCounts.keySet());
        for (String k : keys) {
            int x = before.entityCounts.getOrDefault(k, 0);
            int y = now.entityCounts.getOrDefault(k, 0);
            if (x != y) entities.addProperty(k, (y - x > 0 ? "+" : "") + (y - x) + " (" + x + "→" + y + ")");
        }
        return Json.obj("changedBlocks", changed, "returned", changes.size(), "changes", changes, "entities", entities);
    }

    /** Diferença compacta entre dois SNBT: chaves de topo que mudaram (com valores truncados). */
    private static JsonObject nbtDiff(String before, String after) {
        JsonObject out = new JsonObject();
        try {
            CompoundTag a = net.minecraft.nbt.TagParser.parseCompoundFully(before);
            CompoundTag b = net.minecraft.nbt.TagParser.parseCompoundFully(after);
            java.util.Set<String> keys = new java.util.TreeSet<>(a.keySet());
            keys.addAll(b.keySet());
            for (String k : keys) {
                String va = a.contains(k) ? String.valueOf(a.get(k)) : "∅";
                String vb = b.contains(k) ? String.valueOf(b.get(k)) : "∅";
                if (!va.equals(vb)) out.addProperty(k, trunc(va) + " → " + trunc(vb));
            }
        } catch (Exception e) {
            out.addProperty("raw", trunc(before) + " → " + trunc(after));
        }
        return out;
    }

    private static String trunc(String s) {
        return s.length() > 200 ? s.substring(0, 200) + "…" : s;
    }

    // ------------------------------------------------------------------ condições, espera por condição, eventos

    /** Condições de {@code condition} (objeto) ou {@code conditions} (lista); todas precisam passar. */
    private static List<JsonObject> conditions(JsonObject p) {
        List<JsonObject> out = new ArrayList<>();
        if (p.has("condition") && p.get("condition").isJsonObject()) out.add(p.getAsJsonObject("condition"));
        if (p.has("conditions") && p.get("conditions").isJsonArray()) {
            for (JsonElement e : p.getAsJsonArray("conditions")) {
                if (!e.isJsonObject()) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Cada condição deve ser um objeto.");
                out.add(e.getAsJsonObject());
            }
        }
        if (out.isEmpty()) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Informe 'condition' ou 'conditions'.");
        return out;
    }

    private static BlockPos origin(JsonObject p) {
        int[] o = Json.pos(p, "origin");
        return o == null ? BlockPos.ZERO : blockPos(o);
    }

    private record Evaluation(boolean passed, JsonArray results) {}

    private static Evaluation evaluateAll(ServerLevel level, List<JsonObject> conds, BlockPos origin, long logsAfter) {
        boolean all = true;
        JsonArray results = new JsonArray();
        for (JsonObject c : conds) {
            Conditions.Result r = Conditions.evaluate(level, c, origin, logsAfter);
            all &= r.passed();
            results.add(r.toJson());
        }
        return new Evaluation(all, results);
    }

    private JsonElement check(MinecraftServer server, JsonObject p) {
        ServerLevel level = level(server, p);
        long logsAfter = Json.has(p, "logsAfter") ? p.get("logsAfter").getAsLong() : 0;
        Evaluation ev = evaluateAll(level, conditions(p), origin(p), logsAfter);
        return Json.obj("passed", ev.passed, "gameTime", level.getGameTime(), "results", ev.results);
    }

    /**
     * Avança o tempo até todas as condições passarem ou até {@code maxTicks}. Para exatamente no tick em que a
     * condição ficou verdadeira (avaliada ao fim de cada tick). Não satisfazer não é erro: retorna satisfied=false
     * com esperado × obtido da última avaliação.
     */
    private CompletableFuture<JsonElement> waitUntil(JsonObject p) {
        int maxTicks = Math.max(1, Math.min(72_000, Json.requireInt(p, "maxTicks")));
        boolean fast = Json.bool(p, "fast", true);
        long timeoutMs = Math.max(1_000, Json.integer(p, "timeoutMs", 120_000));
        return game.onServer(server -> {
            ServerLevel level = level(server, p);
            List<JsonObject> conds = conditions(p);
            BlockPos origin = origin(p);
            long logsAfter = LogCapture.lastSeq();
            long start = level.getGameTime();
            Evaluation first = evaluateAll(level, conds, origin, logsAfter);
            if (first.passed) {
                return CompletableFuture.completedFuture((JsonElement) Json.obj("satisfied", true, "ticks", 0,
                        "gameTime", start, "results", first.results));
            }
            return awaitChunksTicking(server).thenCompose(ready -> {
            ServerTickRateManager t = server.tickRateManager();
            boolean frozen = t.isFrozen();
            float originalRate = t.tickrate();
            if (frozen) {
                if (fast) t.setTickRate(FAST_TICK_RATE);
                t.stepGameIfPaused(maxTicks);
            } else if (fast) {
                t.requestGameToSprint(maxTicks);
            }
            Evaluation[] last = {first};
            return TickWaiter.until(() -> {
                        last[0] = evaluateAll(level, conds, origin, logsAfter);
                        return last[0].passed || level.getGameTime() - start >= maxTicks;
                    })
                    .whenComplete((v, e) -> {
                        if (frozen) t.stopStepping();
                        else if (fast) t.stopSprinting();
                        if (t.tickrate() == FAST_TICK_RATE) t.setTickRate(originalRate);
                    })
                    .thenApply(v -> (JsonElement) Json.obj("satisfied", last[0].passed,
                            "ticks", level.getGameTime() - start, "maxTicks", maxTicks,
                            "gameTime", level.getGameTime(), "results", last[0].results));
            });
        }).thenCompose(Function.identity())
                .orTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .exceptionallyCompose(e -> CompletableFuture.failedFuture(
                        e instanceof java.util.concurrent.TimeoutException
                                ? new RpcException(ErrorCode.TIMEOUT, "wait_until não terminou em " + timeoutMs / 1000 + " s.")
                                : e));
    }

    private long pollCursor;

    /** WARN/ERROR do log desde o último poll (ou desde {@code after}). */
    private synchronized JsonElement pollEvents(JsonObject p) {
        long after = Json.has(p, "after") ? p.get("after").getAsLong() : pollCursor;
        boolean errorsOnly = Json.bool(p, "errorsOnly", false);
        int limit = Math.max(1, Math.min(200, Json.integer(p, "limit", 50)));
        List<LogCapture.Entry> all = LogCapture.since(after);
        JsonArray events = new JsonArray();
        int matched = 0;
        for (LogCapture.Entry e : all) {
            if (errorsOnly && !(e.level().equals("ERROR") || e.level().equals("FATAL"))) continue;
            matched++;
            if (events.size() >= limit) continue;
            JsonObject o = Json.obj("seq", e.seq(), "level", e.level(), "logger", e.logger(), "thread", e.thread(),
                    "message", e.message());
            if (e.gameTime() >= 0) o.addProperty("gameTime", e.gameTime());
            if (e.exception() != null) o.addProperty("exception", e.exception());
            events.add(o);
        }
        pollCursor = LogCapture.lastSeq();
        return Json.obj("cursor", pollCursor, "matched", matched, "returned", events.size(), "events", events);
    }

    // ------------------------------------------------------------------ persistência

    /**
     * Simula descarregar e recarregar o chunk para um block entity: salva com metadados (como no disco), descarta a
     * instância e cria outra a partir do NBT salvo. O que o mod não grava no NBT se perde — é isso que se quer testar (R8).
     */
    static JsonObject reloadBlockEntity(ServerLevel level, BlockPos pos) {
        BlockEntity old = level.getBlockEntity(pos);
        if (old == null) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Não há block entity em " + pos.toShortString() + " para recarregar.");
        }
        CompoundTag saved = old.saveWithFullMetadata(level.registryAccess());
        BlockEntity fresh = BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess());
        if (fresh == null) {
            throw new RpcException(ErrorCode.INTERNAL_ERROR, "O block entity em " + pos.toShortString() + " não pôde ser recriado do NBT salvo.");
        }
        old.setRemoved();
        level.getChunkAt(pos).addAndRegisterBlockEntity(fresh);
        level.invalidateCapabilities(pos);
        JsonArray keys = new JsonArray();
        saved.keySet().stream().filter(k -> !k.equals("x") && !k.equals("y") && !k.equals("z") && !k.equals("id")).sorted().forEach(keys::add);
        return Json.obj("pos", Json.pos(pos.getX(), pos.getY(), pos.getZ()), "reloaded", true, "savedKeys", keys,
                "nbtBytes", saved.toString().length());
    }

    // ------------------------------------------------------------------ jogador simulado (FakePlayer)

    /** FakePlayer em modo sobrevivência posicionado diante da face clicada, com o item pedido na mão. */
    static FakePlayer preparePlayer(ServerLevel level, BlockPos pos, Direction face, JsonObject p) {
        FakePlayer fp = FakePlayerFactory.getMinecraft(level);
        fp.getInventory().clearContent();
        String itemId = Json.str(p, "item", null);
        ItemStack stack = itemId == null ? ItemStack.EMPTY : new ItemStack(item(itemId), Math.max(1, Json.integer(p, "count", 1)));
        fp.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Vec3 eye = Vec3.atCenterOf(pos).add(face.getStepX() * 1.5, face.getStepY() * 1.5 - fp.getEyeHeight(), face.getStepZ() * 1.5);
        fp.snapTo(eye.x, eye.y, eye.z, face.getOpposite().toYRot(), face == Direction.UP ? 90 : face == Direction.DOWN ? -90 : 0);
        fp.setShiftKeyDown(Json.bool(p, "sneak", false));
        return fp;
    }

    static JsonObject playerResult(FakePlayer fp, JsonObject out) {
        ItemStack held = fp.getMainHandItem();
        out.add("heldAfter", held.isEmpty() ? Json.obj("item", "minecraft:air", "count", 0)
                : Json.obj("item", itemId(held.getItem()), "count", held.getCount()));
        JsonArray gained = new JsonArray();
        for (int i = 0; i < fp.getInventory().getContainerSize(); i++) {
            if (i == fp.getInventory().getSelectedSlot()) continue;
            ItemStack st = fp.getInventory().getItem(i);
            if (!st.isEmpty()) gained.add(Json.obj("item", itemId(st.getItem()), "count", st.getCount()));
        }
        out.add("inventoryGained", gained);
        fp.getInventory().clearContent();
        fp.setShiftKeyDown(false);
        return out;
    }

    static String resultName(InteractionResult r) {
        return switch (r) {
            case InteractionResult.Success s -> "SUCCESS";
            case InteractionResult.Fail f -> "FAIL";
            case InteractionResult.Pass ps -> "PASS";
            case InteractionResult.TryEmptyHandInteraction t -> "TRY_WITH_EMPTY_HAND";
        };
    }

    /** Clique direito do jogador num bloco (item na mão opcional), como no cliente: bloco primeiro, depois o item. */
    private JsonElement playerUse(MinecraftServer server, JsonObject p) {
        ServerLevel level = level(server, p);
        BlockPos pos = blockPos(Json.requirePos(p, "pos"));
        requireLoaded(level, pos);
        Direction face = face(p);
        FakePlayer fp = preparePlayer(level, pos, face, p);
        ItemStack stack = fp.getMainHandItem();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
        InteractionResult onBlock = fp.gameMode.useItemOn(fp, level, stack, InteractionHand.MAIN_HAND, hit);
        JsonObject out = Json.obj("pos", Json.pos(pos.getX(), pos.getY(), pos.getZ()), "face", face.getSerializedName(),
                "result", resultName(onBlock));
        if (!onBlock.consumesAction() && !stack.isEmpty()) {
            out.addProperty("itemUseResult", resultName(fp.gameMode.useItem(fp, level, fp.getMainHandItem(), InteractionHand.MAIN_HAND)));
        }
        out.addProperty("blockAfter", BlockStateParser.serialize(level.getBlockState(pos)));
        return playerResult(fp, out);
    }

    /** Jogador quebra o bloco em modo sobrevivência (com a ferramenta pedida), gerando os drops normais. */
    private JsonElement playerBreak(MinecraftServer server, JsonObject p) {
        ServerLevel level = level(server, p);
        BlockPos pos = blockPos(Json.requirePos(p, "pos"));
        requireLoaded(level, pos);
        String before = BlockStateParser.serialize(level.getBlockState(pos));
        FakePlayer fp = preparePlayer(level, pos, face(p), p);
        boolean broken = fp.gameMode.destroyBlock(pos);
        JsonObject out = Json.obj("pos", Json.pos(pos.getX(), pos.getY(), pos.getZ()), "blockBefore", before,
                "broken", broken, "blockAfter", BlockStateParser.serialize(level.getBlockState(pos)));
        return playerResult(fp, out);
    }

    private static Direction face(JsonObject p) {
        String s = Json.str(p, "face", "up");
        Direction d = Direction.byName(s.toLowerCase(Locale.ROOT));
        if (d == null) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Face inválida: " + s + " (up, down, north, south, east, west)");
        return d;
    }

    // ------------------------------------------------------------------ comandos

    private JsonElement runCommand(MinecraftServer server, JsonObject p) {
        requireTestWorld();
        String command = Json.requireStr(p, "command").trim();
        if (command.startsWith("/")) command = command.substring(1);
        List<String> messages = new ArrayList<>();
        boolean[] success = {false};
        int[] result = {0};
        CommandSource collector = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                messages.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        CommandSourceStack source = server.createCommandSourceStack()
                .withSource(collector)
                .withLevel(level(server, p))
                .withCallback((ok, value) -> {
                    success[0] = ok;
                    result[0] = value;
                });
        server.getCommands().performPrefixedCommand(source, command);
        return Json.obj("command", command, "success", success[0], "result", result[0],
                "output", Json.arr(messages.stream().map(com.google.gson.JsonPrimitive::new).toList()));
    }

    /** Comandos livres só em mundos de teste (ADR-010/ADR-019): o diretório do jogo deve estar em run/craftai/. */
    static boolean isTestWorld() {
        Path parent = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize().getParent();
        return parent != null && parent.getFileName() != null && parent.getFileName().toString().equals("craftai");
    }

    static void requireTestWorld() {
        Path gameDir = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
        if (!isTestWorld()) {
            throw new RpcException(ErrorCode.NOT_TEST_WORLD,
                    "Comandos livres só são permitidos em mundos de teste do CraftAI (run/craftai/). Diretório atual: " + gameDir);
        }
    }

    // ------------------------------------------------------------------ tempo

    private JsonElement timeControl(MinecraftServer server, JsonObject p) {
        ServerTickRateManager ticks = server.tickRateManager();
        String action = Json.requireStr(p, "action").toLowerCase(Locale.ROOT);
        switch (action) {
            case "freeze" -> ticks.setFrozen(true);
            case "unfreeze" -> ticks.setFrozen(false);
            case "step" -> {
                if (!ticks.isFrozen()) ticks.setFrozen(true);
                ticks.stepGameIfPaused(Math.max(1, Json.integer(p, "ticks", 1)));
            }
            case "sprint" -> ticks.requestGameToSprint(Math.max(1, Json.integer(p, "ticks", 20)));
            case "rate" -> ticks.setTickRate(Math.max(1, Math.min(10_000, Json.integer(p, "ticks", 20))));
            case "query" -> { }
            default -> throw new RpcException(ErrorCode.INVALID_ARGUMENT,
                    "Ação inválida: " + action + " (freeze | unfreeze | step | sprint | rate | query)");
        }
        return timeState(server);
    }

    static JsonObject timeState(MinecraftServer server) {
        ServerTickRateManager t = server.tickRateManager();
        return Json.obj("frozen", t.isFrozen(), "stepping", t.isSteppingForward(), "sprinting", t.isSprinting(),
                "tickRate", t.tickrate(), "gameTime", server.overworld().getGameTime());
    }

    /**
     * Espera {@code ticks} ticks de jogo (gameTime do overworld). Com o jogo congelado, faz step automaticamente.
     * Responde quando os ticks tiverem rodado.
     */
    private CompletableFuture<JsonElement> timeWait(JsonObject p) {
        int ticks = Math.max(1, Math.min(72_000, Json.requireInt(p, "ticks")));
        long timeoutMs = Math.max(1_000, Json.integer(p, "timeoutMs", 60_000));
        return game.onServer(server -> awaitChunksTicking(server).thenCompose(ready -> {
            long target = server.overworld().getGameTime() + ticks;
            ServerTickRateManager t = server.tickRateManager();
            boolean fast = Json.bool(p, "fast", true);
            float originalRate = t.tickrate();
            if (t.isFrozen()) {
                // Step é exato (para no tick N); com fast, eleva o tick rate só durante o step.
                if (fast) t.setTickRate(FAST_TICK_RATE);
                t.stepGameIfPaused(ticks);
            } else if (fast) {
                t.requestGameToSprint(ticks);
            }
            return TickWaiter.until(() -> server.overworld().getGameTime() >= target)
                    .whenComplete((v, e) -> {
                        if (t.tickrate() == FAST_TICK_RATE) t.setTickRate(originalRate);
                    })
                    .thenApply(v -> (JsonElement) timeState(server));
        })).thenCompose(Function.identity())
                .orTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .exceptionallyCompose(e -> CompletableFuture.failedFuture(
                        e instanceof java.util.concurrent.TimeoutException
                                ? new RpcException(ErrorCode.TIMEOUT, "Os " + ticks + " ticks não terminaram em "
                                        + Duration.ofMillis(timeoutMs).toSeconds() + "s (jogo congelado ou lento?).")
                                : e));
    }

    // ------------------------------------------------------------------ utilidades

    static ServerLevel level(MinecraftServer server, JsonObject p) {
        String dim = Json.str(p, "dimension", null);
        if (dim == null) return server.overworld();
        Identifier id = Identifier.tryParse(dim);
        ServerLevel level = id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (level == null) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Dimensão desconhecida: " + dim);
        return level;
    }

    /**
     * Garante que o chunk está carregado e <b>simulando</b>: sem jogadores (servidor de teste), nada faz tick
     * a menos que o chunk esteja force-loaded. Em mundo de teste, force-load automático (como /forceload).
     */
    static void requireLoaded(ServerLevel level, BlockPos pos) {
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        if (isTestWorld()) {
            long key = net.minecraft.world.level.ChunkPos.pack(cx, cz);
            if (!level.getForceLoadedChunks().contains(key)) {
                level.setChunkForced(cx, cz, true);
            }
            if (!chunkTicking(level, key)) PENDING_CHUNKS.add(new PendingChunk(level, key));
        } else if (!level.isLoaded(pos)) {
            throw new RpcException(ErrorCode.CHUNK_NOT_LOADED, "Chunk de " + pos.toShortString() + " não está carregado.");
        }
    }

    private record PendingChunk(ServerLevel level, long key) {}

    /** Chunks forçados que ainda não simulam (vizinhos gerando / entidades carregando de forma assíncrona). */
    private static final List<PendingChunk> PENDING_CHUNKS = new ArrayList<>();
    private static final int CHUNK_READY_MAX_TICKS = 600;

    static boolean chunkTicking(ServerLevel level, long key) {
        BlockPos probe = new BlockPos(net.minecraft.world.level.ChunkPos.getX(key) << 4, 0,
                net.minecraft.world.level.ChunkPos.getZ(key) << 4);
        return level.isPositionTickingWithEntitiesLoaded(key) && level.isPositionEntityTicking(probe);
    }

    /**
     * Completa quando todos os chunks recém force-loaded estiverem simulando blocos e entidades. Sem isso, no modo
     * rápido os ticks passam antes de a arena "ligar" (block entities não tickam, itens dropados ficam invisíveis).
     * Na server thread. Os ticks de servidor seguem com o jogo congelado, então a geração avança.
     */
    static CompletableFuture<Void> awaitChunksTicking(MinecraftServer server) {
        PENDING_CHUNKS.removeIf(c -> chunkTicking(c.level, c.key));
        if (PENDING_CHUNKS.isEmpty()) return CompletableFuture.completedFuture(null);
        int deadline = server.getTickCount() + CHUNK_READY_MAX_TICKS;
        return TickWaiter.until(() -> {
            PENDING_CHUNKS.removeIf(c -> chunkTicking(c.level, c.key));
            if (PENDING_CHUNKS.isEmpty()) return true;
            if (server.getTickCount() >= deadline) {
                CraftAIBridge.LOGGER.warn("[CraftAI] {} chunk(s) não ficaram simulando em {} ticks; seguindo assim mesmo.",
                        PENDING_CHUNKS.size(), CHUNK_READY_MAX_TICKS);
                PENDING_CHUNKS.clear();
                return true;
            }
            return false;
        });
    }

    static void requireLoaded(ServerLevel level, Region r) {
        for (int cx = r.min.getX() >> 4; cx <= r.max.getX() >> 4; cx++) {
            for (int cz = r.min.getZ() >> 4; cz <= r.max.getZ() >> 4; cz++) {
                requireLoaded(level, new BlockPos(cx << 4, r.min.getY(), cz << 4));
            }
        }
    }

    private static Direction side(JsonObject p) {
        String s = Json.str(p, "side", null);
        if (s == null || s.equalsIgnoreCase("none")) return null;
        Direction d = Direction.byName(s.toLowerCase(Locale.ROOT));
        if (d == null) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Lado inválido: " + s + " (up, down, north, south, east, west, none)");
        return d;
    }

    private static String sideText(JsonObject p) {
        String s = Json.str(p, "side", null);
        return s == null ? " (sem lado)" : " no lado " + s;
    }

    static Item item(String id) {
        Identifier key = Identifier.tryParse(id);
        Item item = key == null ? null : BuiltInRegistries.ITEM.getOptional(key).orElse(null);
        if (item == null) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Item desconhecido: " + id);
        return item;
    }

    static String itemId(Item item) {
        return String.valueOf(BuiltInRegistries.ITEM.getKey(item));
    }

    private static String nbt(BlockEntity be, MinecraftServer server) {
        String s = be.saveWithoutMetadata(server.registryAccess()).toString();
        return s.length() > NBT_LIMIT ? s.substring(0, NBT_LIMIT) + "…(truncado)" : s;
    }

    static BlockPos blockPos(int[] p) {
        return new BlockPos(p[0], p[1], p[2]);
    }

    private static JsonArray round(double x, double y, double z) {
        JsonArray a = new JsonArray();
        a.add(Math.round(x * 100) / 100.0);
        a.add(Math.round(y * 100) / 100.0);
        a.add(Math.round(z * 100) / 100.0);
        return a;
    }

    /** Posição única ({@code pos}) ou região ({@code from} + {@code to}, inclusivo). */
    record Region(BlockPos min, BlockPos max) {
        static Region of(JsonObject p) {
            int[] pos = Json.pos(p, "pos");
            int[] from = Json.pos(p, "from");
            int[] to = Json.pos(p, "to");
            if (pos != null) {
                BlockPos b = blockPos(pos);
                return new Region(b, b);
            }
            if (from == null || to == null) {
                throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Informe 'pos' ou 'from' + 'to' ([x, y, z]).");
            }
            BlockPos a = blockPos(from);
            BlockPos b = blockPos(to);
            Region r = new Region(BlockPos.min(a, b), BlockPos.max(a, b));
            if (r.volume() > MAX_VOLUME) {
                throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Região com " + r.volume()
                        + " blocos excede o limite de " + MAX_VOLUME + ". Divida em partes.");
            }
            return r;
        }

        long volume() {
            return (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        }

        Iterable<BlockPos> positions() {
            return BlockPos.betweenClosed(min, max);
        }
    }
}
