package dev.craftai.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.RpcException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Cenários como testes nativos do GameTest (ADR-012): tipo de test instance {@code craftai:scenario}, registro dos
 * cenários compilados ({@code -Dcraftai.scenarios=<dir com .json>}), arenas geradas em memória e execução ao vivo.
 */
final class ScenarioTests {
    static final String PROP_DIR = "craftai.scenarios";
    static final String NAMESPACE = "craftai";

    private static final Map<String, JsonObject> SCENARIOS = new LinkedHashMap<>();
    private static final DeferredRegister<MapCodec<? extends GameTestInstance>> TYPES =
            DeferredRegister.create(Registries.TEST_INSTANCE_TYPE, CraftAIBridge.MODID);
    static final Supplier<MapCodec<? extends GameTestInstance>> SCENARIO_TYPE = TYPES.register("scenario", () -> ScenarioTestInstance.CODEC);

    private ScenarioTests() {}

    static void init(IEventBus modBus) {
        TYPES.register(modBus);
        modBus.addListener(RegisterGameTestsEvent.class, ScenarioTests::registerTests);
    }

    // ------------------------------------------------------------------ carga e registro

    static synchronized Map<String, JsonObject> loadFromDisk() {
        SCENARIOS.clear();
        String dir = System.getProperty(PROP_DIR, "");
        if (dir.isBlank()) return SCENARIOS;
        Path root = Path.of(dir);
        if (!Files.isDirectory(root)) {
            CraftAIBridge.LOGGER.warn("[CraftAI] Diretório de cenários inexistente: {}", root);
            return SCENARIOS;
        }
        try (var files = Files.walk(root)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                try {
                    JsonElement e = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8));
                    JsonArray list = e.isJsonArray() ? e.getAsJsonArray() : wrap(e);
                    for (JsonElement s : list) {
                        JsonObject sc = s.getAsJsonObject();
                        SCENARIOS.put(Json.requireStr(sc, "id"), sc);
                    }
                } catch (IOException | RuntimeException ex) {
                    CraftAIBridge.LOGGER.error("[CraftAI] Cenário inválido ignorado: {} ({})", f, ex.toString());
                }
            }
        } catch (IOException e) {
            CraftAIBridge.LOGGER.error("[CraftAI] Falha ao ler cenários em {}", root, e);
        }
        CraftAIBridge.LOGGER.info("[CraftAI] {} cenário(s) carregado(s) de {}", SCENARIOS.size(), root);
        return SCENARIOS;
    }

    static final String PROP_REPORT_DIR = "craftai.reportDir";

    /** No servidor de GameTest: grava o relatório completo (passos + evidências) para o relatório HTML do plugin. */
    static synchronized void writeReport(JsonObject report) {
        String dir = System.getProperty(PROP_REPORT_DIR, "");
        if (dir.isBlank()) return;
        try {
            Path root = Path.of(dir);
            Files.createDirectories(root);
            String base = Json.str(report, "id", "scenario").replaceAll("[^A-Za-z0-9_.-]+", "_");
            Path f = root.resolve(base + ".json");
            for (int i = 2; Files.exists(f); i++) f = root.resolve(base + "#" + i + ".json"); // --repeatCount
            Files.writeString(f, report.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            CraftAIBridge.LOGGER.warn("[CraftAI] Falha ao gravar relatório do cenário: {}", e.toString());
        }
    }

    private static JsonArray wrap(JsonElement e) {
        JsonArray a = new JsonArray();
        a.add(e);
        return a;
    }

    static synchronized List<String> loadedIds() {
        return List.copyOf(SCENARIOS.keySet());
    }

    static synchronized JsonObject scenario(String id) {
        return SCENARIOS.get(id);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Map<String, JsonObject> all = loadFromDisk();
        if (all.isEmpty()) return;
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(Identifier.fromNamespaceAndPath(NAMESPACE, "default"),
                new TestEnvironmentDefinition.AllOf(List.of()));
        for (JsonObject sc : all.values()) {
            String id = Json.requireStr(sc, "id");
            int timeout = Json.integer(sc, "timeout_ticks", 1200);
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(env, structureId(sc), timeout + 20, 0, true);
            event.registerTest(Identifier.parse(id), new ScenarioTestInstance(id, data));
        }
    }

    // ------------------------------------------------------------------ arenas

    /** Arena: piso de pedra lisa em y = 0 e ar acima, gerada em memória (sem arquivo .nbt). */
    static Identifier structureId(JsonObject sc) {
        JsonObject arena = sc.getAsJsonObject("arena");
        if (arena != null && Json.has(arena, "structure")) return Identifier.parse(arena.get("structure").getAsString());
        int[] s = arenaSize(sc);
        return Identifier.fromNamespaceAndPath(NAMESPACE, "arena/" + s[0] + "x" + s[1] + "x" + s[2]);
    }

    static int[] arenaSize(JsonObject sc) {
        JsonObject arena = sc.getAsJsonObject("arena");
        if (arena == null || !arena.has("size")) return new int[] {5, 4, 5};
        JsonArray a = arena.getAsJsonArray("size");
        return new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()};
    }

    /** Garante (em memória) os templates de arena dos cenários registrados. Chamar com o servidor iniciado. */
    static void ensureArenaTemplates(MinecraftServer server) {
        for (JsonObject sc : List.copyOf(SCENARIOS.values())) {
            JsonObject arena = sc.getAsJsonObject("arena");
            if (arena != null && Json.has(arena, "structure")) continue;
            ensureArena(server, arenaSize(sc));
        }
    }

    static StructureTemplate ensureArena(MinecraftServer server, int[] size) {
        Identifier id = Identifier.fromNamespaceAndPath(NAMESPACE, "arena/" + size[0] + "x" + size[1] + "x" + size[2]);
        var manager = server.getStructureManager();
        var existing = manager.get(id);
        if (existing.isPresent() && existing.get().getSize().getX() == size[0]) return existing.get();
        StructureTemplate template = manager.getOrCreate(id);
        CompoundTag tag = new CompoundTag();
        tag.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
        ListTag sizeTag = new ListTag();
        for (int v : size) sizeTag.add(IntTag.valueOf(v));
        tag.put("size", sizeTag);
        ListTag palette = new ListTag();
        CompoundTag floor = new CompoundTag();
        floor.put("Name", StringTag.valueOf("minecraft:smooth_stone"));
        CompoundTag air = new CompoundTag();
        air.put("Name", StringTag.valueOf("minecraft:air"));
        palette.add(floor);
        palette.add(air);
        tag.put("palette", palette);
        ListTag blocks = new ListTag();
        for (int x = 0; x < size[0]; x++) {
            for (int y = 0; y < size[1]; y++) {
                for (int z = 0; z < size[2]; z++) {
                    CompoundTag b = new CompoundTag();
                    ListTag pos = new ListTag();
                    pos.add(IntTag.valueOf(x));
                    pos.add(IntTag.valueOf(y));
                    pos.add(IntTag.valueOf(z));
                    b.put("pos", pos);
                    b.putInt("state", y == 0 ? 0 : 1);
                    blocks.add(b);
                }
            }
        }
        tag.put("blocks", blocks);
        tag.put("entities", new ListTag());
        template.load(server.registryAccess().lookupOrThrow(Registries.BLOCK), tag);
        return template;
    }

    // ------------------------------------------------------------------ execução ao vivo (MCP)

    private static int liveRuns;

    /**
     * Executa um cenário compilado na instância ao vivo: monta a arena (limpa) em {@code origin} ou numa área reservada,
     * roda o intérprete a cada tick (rápido se o jogo estiver congelado) e responde com o relatório.
     */
    static CompletableFuture<JsonElement> runLive(MinecraftServer server, JsonObject scenario, int[] originOpt) {
        ServerLevel level = server.overworld();
        int[] size = arenaSize(scenario);
        BlockPos origin = originOpt != null ? new BlockPos(originOpt[0], originOpt[1], originOpt[2])
                : new BlockPos(1024 + (liveRuns++ % 8) * 64, -61, 1024);
        ServerOps.requireLoaded(level, new ServerOps.Region(origin.offset(-1, 0, -1),
                origin.offset(size[0], Math.max(size[1], 2) + 1, size[2])));
        return ServerOps.awaitChunksTicking(server).thenCompose(ready -> runPrepared(server, level, scenario, origin, size));
    }

    private static CompletableFuture<JsonElement> runPrepared(MinecraftServer server, ServerLevel level, JsonObject scenario,
                                                              BlockPos origin, int[] size) {
        prepareArena(server, level, scenario, origin, size);
        ScenarioExecution exec = new ScenarioExecution(scenario, level, origin);
        exec.tick(); // tick 0: setup e passos instantâneos
        if (exec.status() != ScenarioExecution.Status.RUNNING) return CompletableFuture.completedFuture(exec.report());
        ServerTickRateManager t = server.tickRateManager();
        boolean frozen = t.isFrozen();
        float originalRate = t.tickrate();
        int budget = Json.integer(scenario, "timeout_ticks", 1200) + 5;
        if (frozen) {
            t.setTickRate(ServerOps.FAST_TICK_RATE);
            t.stepGameIfPaused(budget);
        } else {
            t.requestGameToSprint(budget);
        }
        return TickWaiter.until(() -> {
                    exec.tick();
                    return exec.status() != ScenarioExecution.Status.RUNNING;
                })
                .whenComplete((v, e) -> {
                    if (frozen) t.stopStepping();
                    else t.stopSprinting();
                    if (t.tickrate() == ServerOps.FAST_TICK_RATE) t.setTickRate(originalRate);
                })
                .thenApply(v -> (JsonElement) exec.report());
    }

    private static void prepareArena(MinecraftServer server, ServerLevel level, JsonObject sc, BlockPos origin, int[] size) {
        BlockPos min = origin.offset(-1, 0, -1);
        BlockPos max = origin.offset(size[0], Math.max(size[1], 2) + 1, size[2]);
        ServerOps.requireLoaded(level, new ServerOps.Region(min, max));
        var airParsed = ServerOps.parseBlock(server, "minecraft:air");
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            if (level.getBlockEntity(p) != null || !level.getBlockState(p).isAir()) {
                ServerOps.placeBlock(server, level, p, airParsed, false);
            }
        }
        AABB box = new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1);
        for (Entity e : level.getEntities((Entity) null, box, e -> !(e instanceof Player))) e.discard();
        JsonObject arena = sc.getAsJsonObject("arena");
        if (arena != null && Json.has(arena, "structure")) {
            Identifier id = Identifier.parse(arena.get("structure").getAsString());
            StructureTemplate template = server.getStructureManager().get(id).orElseThrow(() ->
                    new RpcException(ErrorCode.INVALID_ARGUMENT, "Structure template inexistente: " + id));
            template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), 2);
        } else {
            for (int x = 0; x < size[0]; x++) {
                for (int z = 0; z < size[2]; z++) {
                    level.setBlock(origin.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
                }
            }
        }
    }

    // ------------------------------------------------------------------ tipo de test instance

    static final class ScenarioTestInstance extends GameTestInstance {
        static final MapCodec<ScenarioTestInstance> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("scenario").forGetter(ScenarioTestInstance::scenarioId),
                TestData.CODEC.forGetter(ScenarioTestInstance::testData)
        ).apply(i, ScenarioTestInstance::new));

        private final String scenarioId;

        ScenarioTestInstance(String scenarioId, TestData<Holder<TestEnvironmentDefinition<?>>> info) {
            super(info);
            this.scenarioId = scenarioId;
        }

        String scenarioId() {
            return scenarioId;
        }

        TestData<Holder<TestEnvironmentDefinition<?>>> testData() {
            return info();
        }

        @Override
        public void run(GameTestHelper helper) {
            JsonObject sc = scenario(scenarioId);
            if (sc == null) {
                helper.fail(Component.literal("Cenário não carregado: " + scenarioId));
                return;
            }
            ScenarioExecution exec;
            try {
                exec = new ScenarioExecution(sc, helper.getLevel(), helper.absolutePos(BlockPos.ZERO));
            } catch (RuntimeException e) {
                throw internalError(helper, e);
            }
            boolean[] reported = {false};
            helper.onEachTick(() -> {
                if (reported[0]) return;
                try {
                    tickAndReport(helper, exec, reported);
                } catch (GameTestException e) {
                    throw e;
                } catch (RuntimeException e) {
                    reported[0] = true;
                    throw internalError(helper, e);
                }
            });
        }

        /**
         * Uma exceção sem mensagem que escape do teste derruba o GameTestServer do vanilla (UnknownGameTestException com
         * argumento nulo). Converte qualquer erro interno numa falha comum, com o tipo da exceção na mensagem.
         */
        private RuntimeException internalError(GameTestHelper helper, RuntimeException e) {
            CraftAIBridge.LOGGER.error("[CraftAI] Erro interno no cenário {}", scenarioId, e);
            String msg = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
            helper.fail(Component.literal(scenarioId + ": erro interno do CraftAI — " + msg));
            return new IllegalStateException(msg); // inalcançável: helper.fail sempre lança
        }

        private void tickAndReport(GameTestHelper helper, ScenarioExecution exec, boolean[] reported) {
            {
                exec.tick();
                switch (exec.status()) {
                    case RUNNING -> { }
                    case PASSED -> {
                        reported[0] = true;
                        writeReport(exec.report());
                        helper.succeed();
                    }
                    default -> {
                        reported[0] = true;
                        JsonObject report = exec.report();
                        writeReport(report);
                        CraftAIBridge.LOGGER.warn("[CraftAI] Cenário {} falhou: {}", scenarioId, exec.message());
                        helper.fail(Component.literal(scenarioId + ": " + exec.message()));
                    }
                }
            }
        }

        @Override
        public MapCodec<? extends GameTestInstance> codec() {
            return CODEC;
        }

        @Override
        protected MutableComponent typeDescription() {
            return Component.literal("CraftAI scenario");
        }
    }
}
