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
    private static final float FAST_TICK_RATE = 10_000f;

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
        String spec = Json.requireStr(p, "block");
        BlockStateParser.BlockResult parsed;
        try {
            parsed = BlockStateParser.parseForBlock(server.registryAccess().lookupOrThrow(Registries.BLOCK), spec, true);
        } catch (CommandSyntaxException e) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Bloco inválido '" + spec + "': " + e.getMessage());
        }
        int changed = 0;
        boolean keepDrops = Json.bool(p, "dropContents", false);
        for (BlockPos pos : r.positions()) {
            if (level.getBlockEntity(pos) != null) {
                // Substituição limpa: descarta o block entity anterior sem derrubar o conteúdo
                // (senão um bloco idêntico manteria o estado antigo e o teste ficaria contaminado).
                int flags = keepDrops ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
            }
            if (level.setBlock(pos, parsed.blockState(), Block.UPDATE_ALL)) changed++;
            if (parsed.nbt() != null) {
                BlockEntity be = level.getBlockEntity(pos);
                if (be == null) {
                    throw new RpcException(ErrorCode.INVALID_ARGUMENT, "NBT informado, mas o bloco não tem block entity.");
                }
                CompoundTag tag = parsed.nbt().copy();
                be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), tag));
                be.setChanged();
            }
        }
        return Json.obj("block", BlockStateParser.serialize(parsed.blockState()), "positions", r.volume(), "changed", changed);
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

    // ------------------------------------------------------------------ jogador simulado (FakePlayer)

    /** FakePlayer em modo sobrevivência posicionado diante da face clicada, com o item pedido na mão. */
    private static FakePlayer preparePlayer(ServerLevel level, BlockPos pos, Direction face, JsonObject p) {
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

    private static JsonObject playerResult(FakePlayer fp, JsonObject out) {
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

    private static String resultName(InteractionResult r) {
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
        return game.onServer(server -> {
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
        }).thenCompose(Function.identity())
                .orTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .exceptionallyCompose(e -> CompletableFuture.failedFuture(
                        e instanceof java.util.concurrent.TimeoutException
                                ? new RpcException(ErrorCode.TIMEOUT, "Os " + ticks + " ticks não terminaram em "
                                        + Duration.ofMillis(timeoutMs).toSeconds() + "s (jogo congelado ou lento?).")
                                : e));
    }

    // ------------------------------------------------------------------ utilidades

    private static ServerLevel level(MinecraftServer server, JsonObject p) {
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
    private static void requireLoaded(ServerLevel level, BlockPos pos) {
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        if (isTestWorld()) {
            if (!level.getForceLoadedChunks().contains(net.minecraft.world.level.ChunkPos.pack(cx, cz))) {
                level.setChunkForced(cx, cz, true);
            }
        } else if (!level.isLoaded(pos)) {
            throw new RpcException(ErrorCode.CHUNK_NOT_LOADED, "Chunk de " + pos.toShortString() + " não está carregado.");
        }
    }

    private static void requireLoaded(ServerLevel level, Region r) {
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

    private static Item item(String id) {
        Identifier key = Identifier.tryParse(id);
        Item item = key == null ? null : BuiltInRegistries.ITEM.getOptional(key).orElse(null);
        if (item == null) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Item desconhecido: " + id);
        return item;
    }

    private static String itemId(Item item) {
        return String.valueOf(BuiltInRegistries.ITEM.getKey(item));
    }

    private static String nbt(BlockEntity be, MinecraftServer server) {
        String s = be.saveWithoutMetadata(server.registryAccess()).toString();
        return s.length() > NBT_LIMIT ? s.substring(0, NBT_LIMIT) + "…(truncado)" : s;
    }

    private static BlockPos blockPos(int[] p) {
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
