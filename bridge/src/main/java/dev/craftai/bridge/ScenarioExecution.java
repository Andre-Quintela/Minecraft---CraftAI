package dev.craftai.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.RpcException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Intérprete de cenário (vault: Modelo de Cenário, ADR-012). Máquina de estados movida a ticks: cada chamada a
 * {@link #tick()} executa passos instantâneos em sequência até um passo que consome tempo (wait, assert_eventually,
 * assert_never). O mesmo motor roda dentro do GameTest nativo e nas execuções ao vivo via MCP.
 * Posições são relativas a {@code origin} (canto inferior da arena; y = 0 é o piso).
 */
final class ScenarioExecution {
    enum Status { RUNNING, PASSED, FAILED, ERROR, TIMEOUT }

    private record Step(String section, int index, String action, JsonElement body) {}

    private final JsonObject scenario;
    private final ServerLevel level;
    private final MinecraftServer server;
    private final BlockPos origin;
    private final List<Step> steps = new ArrayList<>();
    private final JsonArray results = new JsonArray();
    private final int timeout;
    private final long logsAfter;
    /** Jogador de GUI próprio desta execução (o GameTest roda cenários em paralelo). */
    private final MenuOps.Session gui;

    private int index;
    private int tick;
    private long stepStartTick = -1;
    private Status status = Status.RUNNING;
    private String message;
    private JsonObject failure;

    ScenarioExecution(JsonObject scenario, ServerLevel level, BlockPos origin) {
        this.scenario = scenario;
        this.level = level;
        this.server = level.getServer();
        this.origin = origin;
        this.timeout = Json.integer(scenario, "timeout_ticks", 1200);
        this.logsAfter = LogCapture.lastSeq();
        this.gui = new MenuOps.Session("gui:" + Json.str(scenario, "id", "?") + "@" + origin.asLong());
        for (String section : List.of("setup", "steps")) {
            if (!scenario.has(section)) continue;
            JsonArray arr = scenario.getAsJsonArray(section);
            for (int i = 0; i < arr.size(); i++) {
                JsonObject o = arr.get(i).getAsJsonObject();
                if (o.size() != 1) {
                    throw new RpcException(ErrorCode.INVALID_ARGUMENT, section + "[" + i + "]: passo deve ter exatamente uma ação (recompile o cenário).");
                }
                String action = o.keySet().iterator().next();
                steps.add(new Step(section, i, action, o.get(action)));
            }
        }
    }

    Status status() {
        return status;
    }

    String message() {
        return message;
    }

    private long lastGameTime = Long.MIN_VALUE;

    int ticks() {
        return tick;
    }

    /**
     * Avança um tick do cenário. Idempotente dentro do mesmo tick de jogo: chamadas repetidas sem o gameTime avançar
     * são ignoradas (o tick do cenário acompanha o tick do mundo, não o número de chamadas).
     */
    void tick() {
        if (status != Status.RUNNING) return;
        long now = level.getGameTime();
        if (now == lastGameTime) return;
        lastGameTime = now;
        try {
            while (index < steps.size()) {
                Step s = steps.get(index);
                if (stepStartTick < 0) {
                    stepStartTick = tick;
                    if (PASSIVE.contains(s.action) && baselineDirty) { // estado logo após a última ação do cenário
                        baseline = captureArena();
                        baselineDirty = false;
                    }
                }
                if (!execute(s)) break; // passo consome tempo: continua no próximo tick
                if (!PASSIVE.contains(s.action)) {
                    baselineDirty = true;
                    lastAction = label(s);
                }
                if (status != Status.RUNNING) return;
                index++;
                stepStartTick = -1;
            }
            if (index >= steps.size()) {
                status = Status.PASSED;
                gui.closeQuietly();
                message = "Todos os " + steps.size() + " passos passaram em " + tick + " ticks.";
                return;
            }
            tick++;
            if (tick > timeout) {
                Step s = steps.get(index);
                fail(Status.TIMEOUT, s, "Tempo limite do cenário (" + timeout + " ticks) atingido no passo " + label(s) + ".", null);
            }
        } catch (RpcException e) {
            Step s = index < steps.size() ? steps.get(index) : null;
            fail(Status.ERROR, s, e.getMessage(), null);
        } catch (RuntimeException e) {
            Step s = index < steps.size() ? steps.get(index) : null;
            fail(Status.ERROR, s, e.getClass().getSimpleName() + ": " + e.getMessage(), null);
            CraftAIBridge.LOGGER.error("[CraftAI] Erro executando cenário {}", Json.str(scenario, "id", "?"), e);
        }
    }

    // ------------------------------------------------------------------ passos

    /** @return true se o passo terminou neste tick. */
    private boolean execute(Step s) {
        JsonObject b = s.body.isJsonObject() ? s.body.getAsJsonObject() : null;
        switch (s.action) {
            case "set_block" -> {
                BlockStateParser.BlockResult parsed = ServerOps.parseBlock(server, Json.requireStr(b, "block"));
                ServerOps.placeBlock(server, level, pos(b, "pos"), parsed, false);
                done(s, null);
            }
            case "fill" -> {
                BlockStateParser.BlockResult parsed = ServerOps.parseBlock(server, Json.requireStr(b, "block"));
                BlockPos a = pos(b, "from");
                BlockPos c = pos(b, "to");
                int n = 0;
                for (BlockPos p : BlockPos.betweenClosed(BlockPos.min(a, c), BlockPos.max(a, c))) {
                    ServerOps.placeBlock(server, level, p, parsed, false);
                    n++;
                }
                done(s, Json.obj("blocks", n));
            }
            case "insert", "extract" -> moveItems(s, b, s.action.equals("insert"));
            case "energy_insert", "energy_extract" -> moveEnergy(s, b, s.action.equals("energy_insert"));
            case "use" -> use(s, b);
            case "gui_open" -> {
                gui.player(level);
                JsonObject st = gui.open(level, pos(b, "pos"), b.has("inventory") ? b.getAsJsonArray("inventory") : null);
                done(s, Json.obj("menu", st.get("menu"), "openedVia", st.get("openedVia")));
            }
            case "gui_click" -> {
                gui.player(level);
                done(s, gui.click(Json.integer(b, "slot", -999), Json.str(b, "mode", "pickup"), Json.integer(b, "button", 0)));
            }
            case "gui_button" -> {
                gui.player(level);
                JsonObject r = gui.button(Json.integer(b, "id", 0));
                if (Json.has(b, "accepted") && Json.bool(b, "accepted", true) != r.get("accepted").getAsBoolean()) {
                    fail(Status.FAILED, s, "gui_button " + r.get("id") + ": esperado accepted=" + Json.bool(b, "accepted", true)
                            + ", obtido " + r.get("accepted") + ".", null);
                    return true;
                }
                done(s, r);
            }
            case "gui_close" -> done(s, gui.close());
            case "reload" -> done(s, ServerOps.reloadBlockEntity(level, pos(b, "pos")));
            case "inspector_action" -> done(s, ServerOps.inspectorAction(level, pos(b, "pos"), Json.requireStr(b, "action"),
                    b.has("args") && b.get("args").isJsonObject() ? b.getAsJsonObject("args") : null));
            case "break" -> {
                BlockPos p = pos(b, "pos");
                FakePlayer fp = ServerOps.preparePlayer(level, p, Direction.UP, b);
                boolean broken = fp.gameMode.destroyBlock(p);
                ServerOps.playerResult(fp, new JsonObject());
                done(s, Json.obj("broken", broken));
            }
            case "wait" -> {
                int ticks = s.body.isJsonObject() ? Json.integer(b, "ticks", 1) : s.body.getAsInt();
                if (tick - stepStartTick < ticks) return false;
                done(s, Json.obj("ticks", ticks));
            }
            case "assert" -> {
                ServerOpsEval ev = evaluate(s.body);
                if (!ev.passed) {
                    fail(Status.FAILED, s, "Asserção falhou: " + ev.summary, ev.results);
                    return true;
                }
                done(s, Json.obj("results", ev.results));
            }
            case "assert_eventually" -> {
                int within = Json.integer(b, "within_ticks", 1);
                ServerOpsEval ev = evaluate(b.get("that"));
                if (ev.passed) {
                    done(s, Json.obj("afterTicks", tick - stepStartTick, "results", ev.results));
                    return true;
                }
                if (tick - stepStartTick >= within) {
                    fail(Status.FAILED, s, "Condição não ocorreu em " + within + " ticks: " + ev.summary, ev.results);
                    return true;
                }
                return false;
            }
            case "assert_never" -> {
                int forTicks = Json.integer(b, "for_ticks", 1);
                ServerOpsEval ev = evaluate(b.get("that"));
                if (ev.passed) {
                    fail(Status.FAILED, s, "Condição proibida ocorreu após " + (tick - stepStartTick) + " ticks: " + ev.matched, ev.results);
                    return true;
                }
                if (tick - stepStartTick < forTicks) return false;
                done(s, Json.obj("forTicks", forTicks));
            }
            case "stable" -> {
                int forTicks = Json.integer(b, "for_ticks", 1);
                ServerOpsEval ev = evaluate(b.get("that"));
                if (!ev.passed) {
                    fail(Status.FAILED, s, "Condição deixou de valer após " + (tick - stepStartTick) + " de " + forTicks
                            + " ticks: " + ev.summary, ev.results);
                    return true;
                }
                if (tick - stepStartTick < forTicks) return false;
                done(s, Json.obj("forTicks", forTicks));
            }
            case "command" -> done(s, runCommand(s.body.getAsString()));
            case "screenshot" -> skip(s, "screenshot só é executada no cliente (ignorada no servidor).");
            case "note" -> done(s, Json.obj("note", s.body.getAsString()));
            default -> throw new RpcException(dev.craftai.protocol.ErrorCode.INVALID_ARGUMENT, "Ação desconhecida: " + s.action);
        }
        return true;
    }

    private void moveItems(Step s, JsonObject b, boolean insert) {
        BlockPos p = pos(b, "pos");
        ResourceHandler<ItemResource> items = level.getCapability(Capabilities.Item.BLOCK, p, side(b));
        if (items == null) {
            fail(Status.FAILED, s, "O bloco em " + rel(p) + " não expõe capability de itens.", null);
            return;
        }
        int count = Math.max(1, Json.integer(b, "count", 1));
        int slot = Json.integer(b, "slot", -1);
        String itemId = Json.str(b, "item", null);
        ItemResource res;
        if (itemId != null) res = ItemResource.of(ServerOps.item(itemId));
        else if (!insert && slot >= 0 && slot < items.size()) res = items.getResource(slot);
        else throw new RpcException(dev.craftai.protocol.ErrorCode.INVALID_ARGUMENT, "Informe 'item' (ou 'slot' para extração).");
        int moved = 0;
        if (!res.isEmpty()) {
            try (Transaction tx = Transaction.openRoot()) {
                if (insert) moved = slot >= 0 ? items.insert(slot, res, count, tx) : items.insert(res, count, tx);
                else moved = slot >= 0 ? items.extract(slot, res, count, tx) : items.extract(res, count, tx);
                tx.commit();
            }
        }
        checkExpect(s, b, moved, "itens movidos");
    }

    private void moveEnergy(Step s, JsonObject b, boolean insert) {
        BlockPos p = pos(b, "pos");
        EnergyHandler energy = level.getCapability(Capabilities.Energy.BLOCK, p, side(b));
        if (energy == null) {
            fail(Status.FAILED, s, "O bloco em " + rel(p) + " não expõe capability de energia.", null);
            return;
        }
        int amount = Math.max(1, Json.integer(b, "amount", 1));
        int moved;
        try (Transaction tx = Transaction.openRoot()) {
            moved = insert ? energy.insert(amount, tx) : energy.extract(amount, tx);
            tx.commit();
        }
        checkExpect(s, b, moved, "FE movida");
    }

    private void checkExpect(Step s, JsonObject b, int moved, String what) {
        if (Json.has(b, "expect") && Json.integer(b, "expect", 0) != moved) {
            JsonArray r = new JsonArray();
            r.add(Json.obj("passed", false, "kind", s.action, "expected", Json.obj("moved", Json.integer(b, "expect", 0)),
                    "actual", Json.obj("moved", moved)));
            fail(Status.FAILED, s, "Esperava " + Json.integer(b, "expect", 0) + " " + what + ", obtive " + moved + ".", r);
            return;
        }
        done(s, Json.obj("moved", moved));
    }

    private void use(Step s, JsonObject b) {
        BlockPos p = pos(b, "pos");
        Direction face = Direction.byName(Json.str(b, "face", "up").toLowerCase(Locale.ROOT));
        if (face == null) face = Direction.UP;
        FakePlayer fp = ServerOps.preparePlayer(level, p, face, b);
        ItemStack stack = fp.getMainHandItem();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(p).relative(face, 0.5), face, p, false);
        InteractionResult r = fp.gameMode.useItemOn(fp, level, stack, InteractionHand.MAIN_HAND, hit);
        if (!r.consumesAction() && !stack.isEmpty()) fp.gameMode.useItem(fp, level, fp.getMainHandItem(), InteractionHand.MAIN_HAND);
        JsonObject out = ServerOps.playerResult(fp, Json.obj("result", ServerOps.resultName(r)));
        done(s, out);
    }

    private JsonObject runCommand(String command) {
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        List<String> out = new ArrayList<>();
        CommandSource collector = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                out.add(message.getString());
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
        // Coordenadas relativas (~) do comando partem da origem da arena.
        CommandSourceStack source = server.createCommandSourceStack().withSource(collector).withLevel(level)
                .withPosition(Vec3.atLowerCornerOf(origin));
        server.getCommands().performPrefixedCommand(source, cmd);
        return Json.obj("command", cmd, "output", String.join(" | ", out));
    }

    // ------------------------------------------------------------------ resultados

    /** summary: condições que falharam (esperado × obtido); matched: as que passaram (proibido × observado). */
    private record ServerOpsEval(boolean passed, JsonArray results, String summary, String matched) {}

    private ServerOpsEval evaluate(JsonElement that) {
        List<JsonObject> conds = new ArrayList<>();
        if (that.isJsonArray()) that.getAsJsonArray().forEach(e -> conds.add(e.getAsJsonObject()));
        else conds.add(that.getAsJsonObject());
        boolean all = true;
        JsonArray results = new JsonArray();
        StringBuilder summary = new StringBuilder();
        StringBuilder matched = new StringBuilder();
        for (JsonObject c : conds) {
            Conditions.Result r = Conditions.evaluate(level, c, origin, logsAfter, gui);
            all &= r.passed();
            results.add(r.toJson());
            if (!r.passed()) {
                if (!summary.isEmpty()) summary.append("; ");
                summary.append(r.kind()).append(" esperado ").append(r.expected()).append(", obtido ").append(r.actual());
                if (r.message() != null) summary.append(" (").append(r.message()).append(")");
            } else {
                if (!matched.isEmpty()) matched.append("; ");
                matched.append(r.kind()).append(" proibido ").append(r.expected()).append(", observado ").append(r.actual());
            }
        }
        return new ServerOpsEval(all, results, summary.toString(), matched.toString());
    }

    private void done(Step s, JsonObject detail) {
        JsonObject r = Json.obj("section", s.section, "index", s.index, "action", s.action, "status", "passed", "tick", tick);
        if (detail != null && !detail.isEmpty()) r.add("detail", detail);
        results.add(r);
    }

    private void skip(Step s, String why) {
        results.add(Json.obj("section", s.section, "index", s.index, "action", s.action, "status", "skipped", "tick", tick,
                "message", why));
    }

    private void fail(Status st, Step s, String msg, JsonArray detail) {
        status = st;
        message = msg;
        if (s != null) {
            failure = Json.obj("section", s.section, "index", s.index, "action", s.action, "status", st.name().toLowerCase(Locale.ROOT),
                    "tick", tick, "message", msg);
            if (detail != null) failure.add("results", detail);
            results.add(failure);
        }
        try {
            evidence = collectEvidence();
        } catch (RuntimeException e) {
            evidence = Json.obj("error", "Falha ao coletar evidências: " + e);
        }
        // Só numa falha durante espera/asserção: aí a diferença é exatamente o que o mod fez sozinho desde a última ação.
        if (baseline != null && !baselineDirty && s != null && PASSIVE.contains(s.action)) {
            try {
                JsonObject d = ServerOps.compare(baseline, captureArena(), EVIDENCE_MAX_CHANGES, origin);
                d.addProperty("ticks", level.getGameTime() - baseline.gameTime());
                if (lastAction != null) d.addProperty("afterStep", lastAction);
                evidence.add("changesSinceLastAction", d);
            } catch (RuntimeException e) {
                evidence.addProperty("changesSinceLastAction", "Falha ao comparar com o estado após a última ação: " + e);
            }
        }
        JsonArray hints = diagnose(s, detail, evidence);
        if (!hints.isEmpty()) diagnosis = hints;
        if (gui.isOpen()) {
            try {
                evidence.add("gui", gui.state(true));
            } catch (RuntimeException e) {
                evidence.addProperty("gui", "Menu inválido: " + e.getMessage());
            }
        }
        gui.closeQuietly();
    }

    private JsonObject evidence;
    private JsonArray diagnosis;
    /** Passos que não mexem no mundo: o que muda durante eles é obra do mod (ou do tempo). */
    private static final java.util.Set<String> PASSIVE = java.util.Set.of("wait", "assert", "assert_eventually", "assert_never",
            "stable", "screenshot", "note");
    /** Estado da arena logo após a última ação do cenário: a evidência de falha mostra o que o mod mudou desde então. */
    private ServerOps.Snapshot baseline;
    private boolean baselineDirty = true;
    private String lastAction;
    private static final int EVIDENCE_MAX_CHANGES = 40;

    private ServerOps.Snapshot captureArena() {
        int[] size = arenaSize();
        return ServerOps.capture(level, new ServerOps.Region(origin, origin.offset(size[0] - 1, size[1] - 1, size[2] - 1)), false);
    }

    /**
     * Heurísticas determinísticas sobre a falha (vault: Diagnóstico e Pacote de Evidências). São pistas para o agente,
     * não veredito: exceção nos logs, valor parcial (obtido entre 0 e o esperado), alvo sem capability (setup), arena
     * inalterada desde a última ação do cenário (inert) e prazo estourado (timing).
     */
    private static JsonArray diagnose(Step s, JsonArray results, JsonObject evidence) {
        JsonArray out = new JsonArray();
        if (evidence != null && evidence.has("logs")) {
            for (JsonElement e : evidence.getAsJsonArray("logs")) {
                JsonObject l = e.getAsJsonObject();
                if (l.has("exception") || "ERROR".equals(Json.str(l, "level", ""))) {
                    out.add(Json.obj("kind", "exception", "message", "Erro/exceção no log durante o cenário: "
                            + Json.str(l, "logger", "?") + ": " + trunc(Json.str(l, "message", ""), 200)
                            + " — provável causa; veja evidence.logs."));
                    break;
                }
            }
        }
        if (results != null) {
            for (JsonElement e : results) {
                JsonObject r = e.getAsJsonObject();
                if (Json.bool(r, "passed", true)) continue;
                String msg = Json.str(r, "message", "");
                if (msg.contains("não expõe capability") || msg.startsWith("Não há block entity")) {
                    out.add(Json.obj("kind", "setup", "message", "Alvo ausente ou trocado (" + msg + "): parece problema de setup "
                            + "(posição/bloco do cenário), não de lógica do mod."));
                    continue;
                }
                JsonObject exp = r.has("expected") && r.get("expected").isJsonObject() ? r.getAsJsonObject("expected") : null;
                JsonObject act = r.has("actual") && r.get("actual").isJsonObject() ? r.getAsJsonObject("actual") : null;
                if (exp == null || act == null || !exp.has("equals") || !exp.get("equals").isJsonPrimitive()
                        || !exp.getAsJsonPrimitive("equals").isNumber()) continue;
                Double got = act.has("count") ? (Double) act.get("count").getAsDouble()
                        : act.has("amount") ? (Double) act.get("amount").getAsDouble()
                        : act.has("value") && act.get("value").isJsonPrimitive() && act.getAsJsonPrimitive("value").isNumber()
                        ? (Double) act.get("value").getAsDouble() : null;
                double want = exp.get("equals").getAsDouble();
                if (got != null && got > 0 && got < want) {
                    out.add(Json.obj("kind", "partial", "message", Json.str(r, "kind", "?") + ": obtido " + fmt(got) + " de "
                            + fmt(want) + " esperado(s) — falha parcial (a lógica rodou, mas com quantidade/valor errado)."));
                }
            }
        }
        JsonObject delta = evidence != null && evidence.has("changesSinceLastAction") && evidence.get("changesSinceLastAction").isJsonObject()
                ? evidence.getAsJsonObject("changesSinceLastAction") : null;
        boolean setupHint = false;
        for (JsonElement e : out) setupHint |= "setup".equals(Json.str(e.getAsJsonObject(), "kind", ""));
        if (delta != null && !setupHint && Json.integer(delta, "changedBlocks", -1) == 0 && delta.getAsJsonObject("entities").isEmpty()) {
            out.add(Json.obj("kind", "inert", "message", "Nada mudou na arena nos " + Json.integer(delta, "ticks", 0)
                    + " ticks desde a última ação do cenário (" + Json.str(delta, "afterStep", "início") + "): nenhum bloco, NBT ou "
                    + "entidade. O mod não reagiu — confira energia, entrada, receita e se o block entity tem ticker."));
        }
        if (s != null && s.action.equals("assert_eventually") && out.isEmpty()) {
            out.add(Json.obj("kind", "timing", "message", "A condição não ocorreu dentro do prazo: confira se a máquina "
                    + "chegou a processar (energia, entrada) ou se o prazo do cenário é curto demais."));
        }
        return out;
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
    private static final int EVIDENCE_MAX_BLOCKS = 200;
    private static final int EVIDENCE_MAX_LOGS = 30;
    private static final int EVIDENCE_MAX_ENTITIES = 50;

    /**
     * Pacote de evidências no momento da falha (vault: Diagnóstico e Pacote de Evidências): logs WARN+ desde o início do
     * cenário, blocos não-ar da arena (com NBT resumido dos block entities) e entidades. Posições relativas à arena.
     */
    private JsonObject collectEvidence() {
        JsonArray logs = new JsonArray();
        for (LogCapture.Entry e : LogCapture.since(logsAfter)) {
            if (logs.size() >= EVIDENCE_MAX_LOGS) break;
            JsonObject l = Json.obj("gameTime", e.gameTime(), "level", e.level(), "logger", e.logger(), "message", trunc(e.message(), 400));
            if (e.exception() != null) l.addProperty("exception", trunc(e.exception(), 800));
            logs.add(l);
        }
        int[] size = arenaSize();
        JsonArray blocks = new JsonArray();
        int nonAir = 0;
        BlockPos max = origin.offset(size[0] - 1, size[1] - 1, size[2] - 1);
        for (BlockPos p : BlockPos.betweenClosed(origin, max)) {
            var state = level.getBlockState(p);
            if (state.isAir()) continue;
            if (p.getY() == origin.getY() && state.is(net.minecraft.world.level.block.Blocks.SMOOTH_STONE)) continue; // piso padrão
            nonAir++;
            if (blocks.size() >= EVIDENCE_MAX_BLOCKS) continue;
            JsonObject b = Json.obj("pos", relArr(p), "block", BlockStateParser.serialize(state));
            var be = level.getBlockEntity(p);
            if (be != null) b.addProperty("nbt", trunc(be.saveWithoutMetadata(level.registryAccess()).toString(), 400));
            blocks.add(b);
        }
        JsonArray entities = new JsonArray();
        var box = new net.minecraft.world.phys.AABB(origin.getX(), origin.getY(), origin.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1);
        for (var e : level.getEntities((net.minecraft.world.entity.Entity) null, box, x -> !(x instanceof net.minecraft.world.entity.player.Player))) {
            if (entities.size() >= EVIDENCE_MAX_ENTITIES) break;
            JsonObject o = Json.obj("type", String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())),
                    "pos", Json.pos((int) Math.floor(e.getX()) - origin.getX(), (int) Math.floor(e.getY()) - origin.getY(),
                            (int) Math.floor(e.getZ()) - origin.getZ()));
            if (e instanceof net.minecraft.world.entity.item.ItemEntity ie) {
                o.addProperty("item", String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ie.getItem().getItem())));
                o.addProperty("count", ie.getItem().getCount());
            }
            entities.add(o);
        }
        return Json.obj("gameTime", level.getGameTime(), "logs", logs, "blocks", blocks, "blocksTotal", nonAir,
                "entities", entities);
    }

    private int[] arenaSize() {
        JsonObject arena = scenario.has("arena") ? scenario.getAsJsonObject("arena") : new JsonObject();
        if (arena.has("structure")) {
            var id = net.minecraft.resources.Identifier.tryParse(arena.get("structure").getAsString());
            if (id != null) {
                var t = server.getStructureManager().get(id);
                if (t.isPresent()) {
                    var v = t.get().getSize();
                    return new int[] {Math.max(1, v.getX()), Math.max(1, v.getY()), Math.max(1, v.getZ())};
                }
            }
            return new int[] {16, 8, 16};
        }
        return ScenarioTests.arenaSize(scenario);
    }

    private JsonArray relArr(BlockPos abs) {
        return Json.pos(abs.getX() - origin.getX(), abs.getY() - origin.getY(), abs.getZ() - origin.getZ());
    }

    private static String trunc(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max) + "…";
    }

    private static String label(Step s) {
        return s.section + "[" + s.index + "] " + s.action;
    }

    JsonObject report() {
        JsonObject o = Json.obj("id", Json.str(scenario, "id", "?"), "status", status.name().toLowerCase(Locale.ROOT),
                "ticks", tick, "message", message, "origin", Json.pos(origin.getX(), origin.getY(), origin.getZ()));
        if (scenario.has("covers")) o.add("covers", scenario.get("covers"));
        if (failure != null) o.add("failedStep", failure);
        if (evidence != null) o.add("evidence", evidence);
        if (diagnosis != null) o.add("diagnosis", diagnosis);
        o.addProperty("stepsTotal", steps.size());
        o.add("steps", results);
        return o;
    }

    // ------------------------------------------------------------------ posições

    private BlockPos pos(JsonObject b, String key) {
        int[] p = Json.requirePos(b, key);
        return origin.offset(p[0], p[1], p[2]);
    }

    private String rel(BlockPos abs) {
        BlockPos r = abs.subtract(origin);
        return "[" + r.getX() + ", " + r.getY() + ", " + r.getZ() + "]";
    }

    private static Direction side(JsonObject b) {
        String s = Json.str(b, "side", null);
        return s == null || s.equals("none") ? null : Direction.byName(s);
    }
}
