package dev.craftai.mcp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.craftai.protocol.Json;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Converte o trace de uma sessão exploratória num rascunho de cenário v1 (EP-12, HS-12.2; vault: Da Exploração ao Teste).
 *
 * <p>Regras do gravador:
 * <ul>
 *   <li>Posições absolutas viram relativas a uma arena calculada pelo bounding box de tudo o que foi tocado (margem de 1
 *       bloco; o piso da arena fica logo abaixo do bloco mais baixo).</li>
 *   <li>Ações (colocar blocos, inserir/extrair, usar, quebrar) viram passos; colocações antes da primeira ação de outro
 *       tipo vão para {@code setup}.</li>
 *   <li>Passagem de tempo ({@code wait_ticks}, {@code time_control step/sprint}) vira {@code wait}.</li>
 *   <li>Leituras viram <b>asserções candidatas</b> com o valor observado: {@code inspect} (bloco, slots, energia),
 *       {@code world_get_entities} (itens no chão), {@code world_get_blocks} (até 16 blocos), {@code check_conditions}
 *       (só as que passaram) e {@code wait_until} satisfeito ({@code assert_eventually}).</li>
 *   <li>Quantidades movidas por inserção/extração viram {@code expect}.</li>
 *   <li>Chamadas com erro, outras dimensões e ferramentas sem equivalente viram notas (nada é descartado em silêncio).</li>
 * </ul>
 */
final class DraftGenerator {

    record Draft(String yaml, int steps, List<String> notes, int[] origin, int[] size) {}

    private static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();
    private static final Set<String> POS_KEYS = Set.of("pos", "from", "to", "look_at", "lookAt");
    private static final int MAX_ARENA = dev.craftai.scenario.ScenarioFormat.MAX_ARENA;
    private static final int MAX_BLOCK_ASSERTS = 16;

    private final List<String> notes = new ArrayList<>();
    private final List<JsonObject> setup = new ArrayList<>();
    private final List<JsonObject> steps = new ArrayList<>();
    private int[] origin;
    private long ticks;

    static Draft generate(List<JsonObject> trace, String recording, String id, String title, String spec, List<String> covers) {
        return new DraftGenerator().run(trace, recording, id, title, spec, covers);
    }

    private Draft run(List<JsonObject> trace, String recording, String id, String title, String spec, List<String> covers) {
        // 1. Bounding box de todas as posições usadas por chamadas bem-sucedidas no overworld.
        int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (JsonObject e : trace) {
            if (!usable(e)) continue;
            collect(e.get("args"), min, max);
        }
        if (min[0] == Integer.MAX_VALUE) {
            throw new ToolException(dev.craftai.protocol.ErrorCode.INVALID_ARGUMENT,
                    "A gravação não tem ações com posição para converter.", "Grave uma sessão que monte e verifique algo no mundo.");
        }
        origin = new int[] {min[0] - 1, min[1] - 1, min[2] - 1};
        int[] size = {max[0] - min[0] + 3, max[1] - min[1] + 3, max[2] - min[2] + 3};
        for (int i = 0; i < 3; i++) {
            if (size[i] > MAX_ARENA) {
                notes.add("Área explorada maior que a arena máxima (" + MAX_ARENA + "): eixo " + "xyz".charAt(i) + " = " + size[i]
                        + ". Divida em cenários menores.");
                size[i] = MAX_ARENA;
            }
        }

        // 2. Passos.
        boolean inSetup = true;
        for (JsonObject e : trace) {
            String tool = Json.str(e, "tool", "");
            if (e.has("error")) {
                notes.add("#" + Json.integer(e, "seq", 0) + " " + tool + " falhou na exploração (" + Json.str(e, "error", "") + "): ignorado.");
                continue;
            }
            JsonObject args = e.has("args") && e.get("args").isJsonObject() ? e.getAsJsonObject("args") : new JsonObject();
            JsonObject result = e.has("result") && e.get("result").isJsonObject() ? e.getAsJsonObject("result") : new JsonObject();
            String dim = Json.str(args, "dimension", "minecraft:overworld");
            if (!dim.equals("minecraft:overworld")) {
                notes.add("#" + Json.integer(e, "seq", 0) + " " + tool + " em " + dim + ": cenários rodam no overworld; ignorado.");
                continue;
            }
            List<JsonObject> out = convert(tool, args, result, Json.integer(e, "seq", 0));
            if (out == null || out.isEmpty()) continue; // ex.: time_control freeze não encerra a fase de setup
            boolean placement = tool.equals("world_set_blocks");
            if (inSetup && placement) {
                setup.addAll(out);
            } else {
                inSetup = false;
                steps.addAll(out);
            }
        }
        steps.add(Json.obj("assert", Json.obj("logs", Json.obj("level", "ERROR")))); // candidata: nenhum ERROR
        if (steps.size() == 1 && setup.isEmpty()) notes.add("Nenhuma ação convertível na gravação.");

        long timeout = Math.max(100, ticks + 100);
        String yaml = emit(recording, id, title, spec, covers, size, timeout);
        return new Draft(yaml, setup.size() + steps.size(), notes, origin, size);
    }

    private static boolean usable(JsonObject e) {
        if (e.has("error") || !e.has("args") || !e.get("args").isJsonObject()) return false;
        String dim = Json.str(e.getAsJsonObject("args"), "dimension", "minecraft:overworld");
        String tool = Json.str(e, "tool", "");
        // Câmera de screenshot e comandos livres não definem a arena.
        return dim.equals("minecraft:overworld") && !tool.equals("command_run") && !tool.equals("screenshot")
                && !tool.startsWith("snapshot_") && !tool.startsWith("instance_");
    }

    private static void collect(JsonElement el, int[] min, int[] max) {
        if (el == null || el.isJsonNull()) return;
        if (el.isJsonObject()) {
            for (Map.Entry<String, JsonElement> en : el.getAsJsonObject().entrySet()) {
                if (POS_KEYS.contains(en.getKey()) && isPos(en.getValue())) {
                    JsonArray a = en.getValue().getAsJsonArray();
                    for (int i = 0; i < 3; i++) {
                        int v = (int) Math.floor(a.get(i).getAsDouble());
                        min[i] = Math.min(min[i], v);
                        max[i] = Math.max(max[i], v);
                    }
                } else {
                    collect(en.getValue(), min, max);
                }
            }
        } else if (el.isJsonArray()) {
            el.getAsJsonArray().forEach(x -> collect(x, min, max));
        }
    }

    private static boolean isPos(JsonElement e) {
        if (!e.isJsonArray() || e.getAsJsonArray().size() != 3) return false;
        for (JsonElement x : e.getAsJsonArray()) if (!x.isJsonPrimitive() || !x.getAsJsonPrimitive().isNumber()) return false;
        return true;
    }

    private JsonArray rel(JsonElement abs) {
        JsonArray a = abs.getAsJsonArray();
        JsonArray r = new JsonArray();
        for (int i = 0; i < 3; i++) r.add((int) Math.floor(a.get(i).getAsDouble()) - origin[i]);
        return r;
    }

    /** Cópia profunda com todas as posições convertidas para relativas à arena. */
    private JsonElement relAll(JsonElement el) {
        if (el.isJsonObject()) {
            JsonObject o = new JsonObject();
            for (Map.Entry<String, JsonElement> en : el.getAsJsonObject().entrySet()) {
                if (en.getKey().equals("origin")) continue;
                o.add(en.getKey(), POS_KEYS.contains(en.getKey()) && isPos(en.getValue()) ? rel(en.getValue()) : relAll(en.getValue()));
            }
            return o;
        }
        if (el.isJsonArray()) {
            JsonArray a = new JsonArray();
            el.getAsJsonArray().forEach(x -> a.add(relAll(x)));
            return a;
        }
        return el.deepCopy();
    }

    private static JsonObject step(String action, JsonElement body) {
        JsonObject o = new JsonObject();
        o.add(action, body);
        return o;
    }

    private static void copy(JsonObject from, JsonObject to, String... keys) {
        for (String k : keys) if (from.has(k) && !from.get(k).isJsonNull()) to.add(k, from.get(k).deepCopy());
    }

    private List<JsonObject> convert(String tool, JsonObject args, JsonObject result, int seq) {
        List<JsonObject> out = new ArrayList<>();
        switch (tool) {
            case "world_set_blocks" -> {
                if (Json.has(args, "pos")) {
                    out.add(step("set_block", Json.obj("pos", rel(args.get("pos")), "block", Json.str(args, "block", "minecraft:air"))));
                } else if (Json.has(args, "from") && Json.has(args, "to")) {
                    out.add(step("fill", Json.obj("from", rel(args.get("from")), "to", rel(args.get("to")),
                            "block", Json.str(args, "block", "minecraft:air"))));
                }
            }
            case "inventory_insert", "inventory_extract" -> {
                JsonObject b = Json.obj("pos", rel(args.get("pos")));
                copy(args, b, "item", "count", "slot", "side");
                if (result.has("moved")) b.add("expect", result.get("moved"));
                out.add(step(tool.equals("inventory_insert") ? "insert" : "extract", b));
            }
            case "energy_insert", "energy_extract" -> {
                JsonObject b = Json.obj("pos", rel(args.get("pos")));
                copy(args, b, "amount", "side");
                if (result.has("moved")) b.add("expect", result.get("moved"));
                out.add(step(tool, b));
            }
            case "player_use" -> {
                JsonObject b = Json.obj("pos", rel(args.get("pos")));
                copy(args, b, "item", "count", "face", "sneak");
                out.add(step("use", b));
            }
            case "player_break" -> {
                JsonObject b = Json.obj("pos", rel(args.get("pos")));
                copy(args, b, "item");
                out.add(step("break", b));
            }
            case "gui_open" -> {
                JsonObject b = Json.obj("pos", rel(args.get("pos")));
                copy(args, b, "inventory");
                out.add(step("gui_open", b));
            }
            case "gui_click" -> {
                JsonObject b = Json.obj("slot", Json.integer(args, "slot", -999));
                String mode = Json.str(args, "mode", "pickup");
                if (!mode.equals("pickup")) b.addProperty("mode", mode);
                if (Json.integer(args, "button", 0) != 0) b.addProperty("button", Json.integer(args, "button", 0));
                out.add(step("gui_click", b));
            }
            case "gui_button" -> {
                JsonObject b = Json.obj("id", Json.integer(args, "id", 0));
                if (result.has("accepted")) b.add("accepted", result.get("accepted"));
                out.add(step("gui_button", b));
            }
            case "gui_close" -> out.add(step("gui_close", new JsonObject()));
            case "block_reload" -> out.add(step("reload", Json.obj("pos", rel(args.get("pos")))));
            case "inspector_action" -> {
                JsonObject b = Json.obj("pos", rel(args.get("pos")), "action", Json.str(args, "action", "?"));
                if (args.has("args")) b.add("args", args.get("args"));
                out.add(step("inspector_action", b));
            }
            case "gui_state" -> {
                JsonArray candidates = guiAsserts(result);
                if (!candidates.isEmpty()) out.add(step("assert", candidates.size() == 1 ? candidates.get(0) : candidates));
            }
            case "wait_ticks" -> out.add(waitStep(Json.integer(args, "ticks", 1)));
            case "time_control" -> {
                String action = Json.str(args, "action", "");
                if (action.equals("step") || action.equals("sprint")) {
                    out.add(waitStep(Json.integer(args, "ticks", action.equals("step") ? 1 : 20)));
                } else if (action.equals("unfreeze")) {
                    notes.add("#" + seq + " time_control unfreeze: o tempo correu em tempo real entre chamadas; os waits do rascunho "
                            + "podem não reproduzir a exploração. Prefira explorar com o jogo congelado.");
                }
            }
            case "wait_until" -> {
                JsonElement conds = args.has("conditions") ? args.get("conditions") : args.get("condition");
                if (conds == null) return null;
                int maxTicks = Json.integer(args, "maxTicks", 100);
                if (Json.bool(result, "satisfied", false)) {
                    long took = result.has("ticks") ? result.get("ticks").getAsLong() : maxTicks;
                    ticks += took;
                    out.add(step("assert_eventually", Json.obj("within_ticks", maxTicks, "that", relAll(conds))));
                } else {
                    ticks += maxTicks;
                    notes.add("#" + seq + " wait_until não foi satisfeito em " + maxTicks + " ticks: virou wait + nota.");
                    out.add(waitStep(maxTicks));
                    out.add(step("note", new com.google.gson.JsonPrimitive("wait_until não satisfeito na exploração: "
                            + COMPACT.toJson(relAll(conds)))));
                }
            }
            case "check_conditions" -> {
                JsonArray conds = new JsonArray();
                if (args.has("conditions") && args.get("conditions").isJsonArray()) conds = args.getAsJsonArray("conditions");
                else if (args.has("condition")) conds.add(args.get("condition"));
                JsonArray results = result.has("results") && result.get("results").isJsonArray() ? result.getAsJsonArray("results") : new JsonArray();
                JsonArray passed = new JsonArray();
                for (int i = 0; i < conds.size(); i++) {
                    boolean ok = i < results.size() && results.get(i).isJsonObject() && Json.bool(results.get(i).getAsJsonObject(), "passed", false);
                    if (ok) passed.add(relAll(conds.get(i)));
                    else notes.add("#" + seq + " condição que falhou na exploração não virou asserção: " + COMPACT.toJson(conds.get(i)));
                }
                if (!passed.isEmpty()) out.add(step("assert", passed.size() == 1 ? passed.get(0) : passed));
            }
            case "inspect" -> {
                JsonArray candidates = inspectAsserts(args, result);
                if (!candidates.isEmpty()) out.add(step("assert", candidates.size() == 1 ? candidates.get(0) : candidates));
            }
            case "world_get_entities" -> {
                JsonArray candidates = entityAsserts(args, result);
                if (!candidates.isEmpty()) out.add(step("assert", candidates.size() == 1 ? candidates.get(0) : candidates));
            }
            case "world_get_blocks" -> {
                JsonArray blocks = result.has("blocks") ? result.getAsJsonArray("blocks") : new JsonArray();
                if (blocks.size() > MAX_BLOCK_ASSERTS || Json.bool(result, "truncated", false)) {
                    notes.add("#" + seq + " world_get_blocks com " + blocks.size() + " blocos: grande demais para virar asserções.");
                    return null;
                }
                JsonArray candidates = new JsonArray();
                for (JsonElement b : blocks) {
                    JsonObject bo = b.getAsJsonObject();
                    candidates.add(Json.obj("block", blockCondition(rel(bo.get("pos")), Json.str(bo, "block", ""))));
                }
                if (!candidates.isEmpty()) out.add(step("assert", candidates.size() == 1 ? candidates.get(0) : candidates));
            }
            case "screenshot" -> {
                JsonObject b = new JsonObject();
                if (Json.has(args, "from")) b.add("from", rel(args.get("from")));
                if (Json.has(args, "lookAt")) b.add("look_at", rel(args.get("lookAt")));
                b.addProperty("name", "shot_" + seq);
                out.add(step("screenshot", b));
            }
            case "command_run" -> {
                out.add(step("command", new com.google.gson.JsonPrimitive(Json.str(args, "command", ""))));
                notes.add("#" + seq + " command_run copiado como está: coordenadas absolutas no comando precisam virar relativas "
                        + "(~) à origem da arena.");
            }
            default -> {
                return null; // instâncias, cenários etc.: sem equivalente em cenário
            }
        }
        return out;
    }

    private JsonObject waitStep(int n) {
        ticks += n;
        return step("wait", new com.google.gson.JsonPrimitive(n));
    }

    /** Candidatas a partir de gui_state: slots do bloco (conteúdo ou vazio) e data slots (valor exato). */
    private static JsonArray guiAsserts(JsonObject result) {
        JsonArray out = new JsonArray();
        JsonArray slots = result.has("slots") && result.get("slots").isJsonArray() ? result.getAsJsonArray("slots") : new JsonArray();
        for (JsonElement e : slots) {
            JsonObject so = e.getAsJsonObject();
            if (!"block".equals(Json.str(so, "role", ""))) continue;
            int count = Json.integer(so, "count", 0);
            out.add(Json.obj("gui", count == 0 ? Json.obj("slot", so.get("slot"), "empty", true)
                    : Json.obj("slot", so.get("slot"), "item", Json.str(so, "item", ""), "equals", count)));
        }
        if (result.has("data") && result.get("data").isJsonArray()) {
            JsonArray data = result.getAsJsonArray("data");
            for (int i = 0; i < data.size(); i++) out.add(Json.obj("gui", Json.obj("data", i, "equals", data.get(i))));
        }
        return out;
    }

    private JsonArray inspectAsserts(JsonObject args, JsonObject result) {
        JsonArray out = new JsonArray();
        if (!Json.has(args, "pos")) return out;
        JsonArray pos = rel(args.get("pos"));
        String side = Json.str(args, "side", null);
        if (result.has("block")) out.add(Json.obj("block", blockCondition(pos, Json.str(result, "block", ""))));
        JsonObject caps = result.has("capabilities") ? result.getAsJsonObject("capabilities") : new JsonObject();
        if (caps.has("items")) {
            JsonObject items = caps.getAsJsonObject("items");
            JsonArray contents = items.has("contents") ? items.getAsJsonArray("contents") : new JsonArray();
            if (contents.isEmpty()) {
                JsonObject c = Json.obj("pos", pos, "empty", true);
                if (side != null) c.addProperty("side", side);
                out.add(Json.obj("inventory", c));
            }
            for (JsonElement s : contents) {
                JsonObject so = s.getAsJsonObject();
                JsonObject c = Json.obj("pos", pos, "slot", so.get("slot"), "item", Json.str(so, "item", ""), "equals", so.get("count"));
                if (side != null) c.addProperty("side", side);
                out.add(Json.obj("inventory", c));
            }
        }
        if (caps.has("energy")) {
            JsonObject c = Json.obj("pos", pos, "equals", caps.getAsJsonObject("energy").get("amount"));
            if (side != null) c.addProperty("side", side);
            out.add(Json.obj("energy", c));
        }
        return out;
    }

    private JsonArray entityAsserts(JsonObject args, JsonObject result) {
        JsonArray out = new JsonArray();
        JsonArray from;
        JsonArray to;
        if (Json.has(args, "from") && Json.has(args, "to")) {
            from = rel(args.get("from"));
            to = rel(args.get("to"));
        } else if (Json.has(args, "pos")) {
            from = rel(args.get("pos"));
            to = from.deepCopy();
        } else {
            return out;
        }
        if (result.has("matched") && result.get("matched").getAsInt() > Json.integer(result, "returned", 0)) {
            notes.add("world_get_entities truncado: contagens candidatas podem estar incompletas.");
        }
        Map<String, Long> items = new LinkedHashMap<>();
        Map<String, Long> types = new LinkedHashMap<>();
        for (JsonElement e : result.has("entities") ? result.getAsJsonArray("entities") : new JsonArray()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("item")) items.merge(Json.str(o, "item", ""), (long) Json.integer(o, "count", 1), Long::sum);
            else types.merge(Json.str(o, "type", ""), 1L, Long::sum);
        }
        String typeFilter = Json.str(args, "type", null);
        if (items.isEmpty() && types.isEmpty()) {
            JsonObject c = Json.obj("from", from, "to", to, "equals", 0);
            if (typeFilter != null) c.addProperty("type", typeFilter);
            out.add(Json.obj("entities", c));
        }
        items.forEach((item, n) -> out.add(Json.obj("entities", Json.obj("from", from, "to", to, "item", item, "equals", n))));
        types.forEach((type, n) -> out.add(Json.obj("entities", Json.obj("from", from, "to", to, "type", type, "equals", n))));
        return out;
    }

    /** "mod:x[a=b,c=d]" → {pos, is: "mod:x", properties: {a: "b", c: "d"}}. NBT ({...}) é ignorado. */
    static JsonObject blockCondition(JsonArray pos, String serialized) {
        String s = serialized;
        int brace = s.indexOf('{');
        if (brace >= 0) s = s.substring(0, brace);
        JsonObject c = Json.obj("pos", pos);
        int br = s.indexOf('[');
        String id = br < 0 ? s : s.substring(0, br);
        if (id.equals("minecraft:air")) {
            c.addProperty("air", true);
            return c;
        }
        c.addProperty("is", id);
        if (br >= 0 && s.endsWith("]")) {
            JsonObject props = new JsonObject();
            for (String kv : s.substring(br + 1, s.length() - 1).split(",")) {
                int eq = kv.indexOf('=');
                if (eq > 0) props.addProperty(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
            }
            if (!props.isEmpty()) c.add("properties", props);
        }
        return c;
    }

    // ------------------------------------------------------------------ YAML

    private String emit(String recording, String id, String title, String spec, List<String> covers, int[] size, long timeout) {
        StringBuilder y = new StringBuilder();
        y.append("# Rascunho gerado por recording_to_draft a partir da gravação ").append(recording).append(" em ")
                .append(LocalDate.now()).append(".\n");
        y.append("# Origem da arena na exploração: ").append(origin[0]).append(' ').append(origin[1]).append(' ').append(origin[2])
                .append(" (posições abaixo são relativas a ela; y = 0 é o piso).\n");
        y.append("# Revise: as asserções vieram de leituras e usam os valores observados. Remova as que não fazem parte da\n");
        y.append("# regra, ajuste limites de ticks e rode scenario_run numa instância limpa antes de propor aprovação.\n");
        for (String n : notes) y.append("# NOTA: ").append(n.replace('\n', ' ')).append('\n');
        y.append("craftai: 1\n");
        y.append("id: ").append(id).append('\n');
        y.append("title: ").append(quote(title == null || title.isBlank() ? "Rascunho de " + recording : title)).append('\n');
        if (spec != null && !spec.isBlank()) y.append("spec: ").append(quote(spec)).append('\n');
        if (covers != null && !covers.isEmpty()) y.append("covers: ").append(COMPACT.toJson(covers)).append('\n');
        y.append("arena: { size: [").append(size[0]).append(", ").append(size[1]).append(", ").append(size[2]).append("] }\n");
        y.append("timeout_ticks: ").append(timeout).append('\n');
        if (!setup.isEmpty()) {
            y.append("setup:\n");
            for (JsonObject s : setup) line(y, s);
        }
        y.append("steps:\n");
        for (JsonObject s : steps) line(y, s);
        return y.toString();
    }

    private static void line(StringBuilder y, JsonObject step) {
        String action = step.keySet().iterator().next();
        y.append("  - ").append(action).append(": ").append(COMPACT.toJson(step.get(action))).append('\n');
    }

    private static String quote(String s) {
        return COMPACT.toJson(s);
    }
}
