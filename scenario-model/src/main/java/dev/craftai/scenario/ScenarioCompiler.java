package dev.craftai.scenario;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;
import org.yaml.snakeyaml.nodes.Tag;

/**
 * Compila um cenário YAML (ou JSON) para o modelo JSON normalizado que o intérprete executa.
 * Valida contra o formato v1 e expande {@code parameters} em uma instância por linha.
 */
public final class ScenarioCompiler {
    private static final Pattern VAR = Pattern.compile("\\$\\{([A-Za-z0-9_]+)}");

    /** Resultado: cenários expandidos (vazio se houver problemas) e a lista de problemas. */
    public record Result(List<JsonObject> scenarios, List<Problem> problems) {
        public boolean ok() {
            return problems.isEmpty();
        }
    }

    private final Map<String, Integer> lines = new HashMap<>();
    private final List<Problem> problems = new ArrayList<>();

    private ScenarioCompiler() {}

    public static Result compile(String text, String source) {
        return new ScenarioCompiler().run(text, source);
    }

    private Result run(String text, String source) {
        Node root;
        try {
            LoaderOptions opts = new LoaderOptions();
            opts.setAllowDuplicateKeys(false);
            opts.setCodePointLimit(1_000_000);
            root = new Yaml(new SafeConstructor(opts)).compose(new StringReader(text));
        } catch (MarkedYAMLException e) {
            int line = e.getProblemMark() == null ? 0 : e.getProblemMark().getLine() + 1;
            return new Result(List.of(), List.of(new Problem("", line, "YAML inválido: " + e.getProblem())));
        } catch (RuntimeException e) {
            return new Result(List.of(), List.of(new Problem("", 0, "YAML inválido: " + e.getMessage())));
        }
        if (root == null) return new Result(List.of(), List.of(new Problem("", 0, "Arquivo vazio.")));
        JsonElement tree = toJson(root, "");
        if (!tree.isJsonObject()) {
            return new Result(List.of(), List.of(new Problem("", line(""), "O cenário deve ser um objeto (mapa).")));
        }
        JsonObject sc = tree.getAsJsonObject();
        validate(sc);
        if (!problems.isEmpty()) return new Result(List.of(), List.copyOf(problems));
        List<JsonObject> out = expand(sc, source);
        return new Result(problems.isEmpty() ? out : List.of(), List.copyOf(problems));
    }

    // ------------------------------------------------------------------ YAML → JSON (com linhas)

    private JsonElement toJson(Node node, String path) {
        lines.putIfAbsent(path, node.getStartMark() == null ? 0 : node.getStartMark().getLine() + 1);
        if (node instanceof MappingNode m) {
            JsonObject o = new JsonObject();
            for (NodeTuple t : m.getValue()) {
                if (!(t.getKeyNode() instanceof ScalarNode k)) {
                    problems.add(new Problem(path, line(t.getKeyNode()), "Chave deve ser texto."));
                    continue;
                }
                String key = k.getValue();
                String child = path.isEmpty() ? key : path + "." + key;
                o.add(key, toJson(t.getValueNode(), child));
            }
            return o;
        }
        if (node instanceof SequenceNode s) {
            JsonArray a = new JsonArray();
            List<Node> items = s.getValue();
            for (int i = 0; i < items.size(); i++) a.add(toJson(items.get(i), path + "[" + i + "]"));
            return a;
        }
        ScalarNode sc = (ScalarNode) node;
        String v = sc.getValue();
        Tag tag = sc.getTag();
        if (Tag.NULL.equals(tag)) return JsonNull.INSTANCE;
        if (Tag.BOOL.equals(tag)) return new JsonPrimitive(v.equalsIgnoreCase("true") || v.equalsIgnoreCase("yes") || v.equalsIgnoreCase("on"));
        if (Tag.INT.equals(tag)) {
            try {
                return new JsonPrimitive(Long.parseLong(v.replace("_", "")));
            } catch (NumberFormatException e) {
                return new JsonPrimitive(v);
            }
        }
        if (Tag.FLOAT.equals(tag)) {
            try {
                return new JsonPrimitive(Double.parseDouble(v.replace("_", "")));
            } catch (NumberFormatException e) {
                return new JsonPrimitive(v);
            }
        }
        return new JsonPrimitive(v);
    }

    private int line(Node n) {
        return n.getStartMark() == null ? 0 : n.getStartMark().getLine() + 1;
    }

    private int line(String path) {
        String p = path;
        while (true) {
            Integer l = lines.get(p);
            if (l != null) return l;
            if (p.isEmpty()) return 0;
            int cut = Math.max(p.lastIndexOf('.'), p.lastIndexOf('['));
            p = cut < 0 ? "" : p.substring(0, cut);
        }
    }

    private void problem(String path, String message) {
        problems.add(new Problem(path, line(path), message));
    }

    // ------------------------------------------------------------------ validação

    private void validate(JsonObject sc) {
        for (String k : sc.keySet()) {
            if (!ScenarioFormat.TOP_LEVEL.contains(k)) problem(k, "Campo desconhecido. Permitidos: " + ScenarioFormat.TOP_LEVEL);
        }
        if (!sc.has("craftai")) problem("craftai", "Obrigatório: versão do formato (craftai: 1).");
        else if (!isInt(sc.get("craftai")) || sc.get("craftai").getAsInt() != ScenarioFormat.VERSION) {
            problem("craftai", "Versão do formato não suportada (use 1).");
        }
        if (!sc.has("id") || !isString(sc.get("id"))) problem("id", "Obrigatório: id no formato modid:caminho (ex.: meumod:maquina/basico).");
        else if (!ScenarioFormat.ID.matcher(sc.get("id").getAsString()).matches()) {
            problem("id", "Id inválido: use minúsculas, dígitos e _ . - / no formato modid:caminho.");
        }
        optionalString(sc, "title");
        optionalString(sc, "description");
        optionalString(sc, "spec");
        if (sc.has("covers") && !isStringArray(sc.get("covers"))) problem("covers", "Deve ser uma lista de regras (ex.: [R1, R2]).");
        if (sc.has("tags") && !isStringArray(sc.get("tags"))) problem("tags", "Deve ser uma lista de textos.");
        if (sc.has("timeout_ticks")) {
            JsonElement t = sc.get("timeout_ticks");
            if (!isInt(t) || t.getAsInt() < 1 || t.getAsInt() > 72_000) problem("timeout_ticks", "Deve ser inteiro entre 1 e 72000.");
        }
        if (sc.has("arena")) validateArena(sc.get("arena"));
        boolean hasSteps = false;
        for (String section : List.of("setup", "steps")) {
            if (!sc.has(section)) continue;
            JsonElement e = sc.get(section);
            if (!e.isJsonArray()) {
                problem(section, "Deve ser uma lista de passos.");
                continue;
            }
            JsonArray arr = e.getAsJsonArray();
            if (section.equals("steps")) hasSteps = arr.size() > 0;
            for (int i = 0; i < arr.size(); i++) validateStep(arr.get(i), section + "[" + i + "]");
        }
        if (!hasSteps) problem("steps", "Obrigatório: ao menos um passo.");
        if (sc.has("parameters")) {
            JsonElement p = sc.get("parameters");
            if (!p.isJsonArray() || p.getAsJsonArray().isEmpty()) problem("parameters", "Deve ser uma lista não vazia de objetos.");
            else {
                for (int i = 0; i < p.getAsJsonArray().size(); i++) {
                    if (!p.getAsJsonArray().get(i).isJsonObject()) problem("parameters[" + i + "]", "Cada linha deve ser um objeto.");
                }
            }
        }
    }

    private void validateArena(JsonElement e) {
        if (!e.isJsonObject()) {
            problem("arena", "Deve ser um objeto: {size: [x, y, z]} ou {structure: modid:caminho}.");
            return;
        }
        JsonObject a = e.getAsJsonObject();
        for (String k : a.keySet()) {
            if (!List.of("size", "structure").contains(k)) problem("arena." + k, "Campo desconhecido (size | structure).");
        }
        if (a.has("size")) {
            JsonElement s = a.get("size");
            if (!isIntArray(s, 3)) problem("arena.size", "Deve ser [x, y, z].");
            else {
                for (JsonElement v : s.getAsJsonArray()) {
                    if (v.getAsInt() < 1 || v.getAsInt() > ScenarioFormat.MAX_ARENA) {
                        problem("arena.size", "Cada dimensão deve estar entre 1 e " + ScenarioFormat.MAX_ARENA + ".");
                        break;
                    }
                }
            }
        }
        if (a.has("structure") && (!isString(a.get("structure")) || !ScenarioFormat.ID.matcher(a.get("structure").getAsString()).matches())) {
            problem("arena.structure", "Id de structure template inválido.");
        }
        if (a.has("size") && a.has("structure")) problem("arena", "Use size OU structure, não ambos.");
    }

    private void validateStep(JsonElement e, String path) {
        if (!e.isJsonObject() || e.getAsJsonObject().size() != 1) {
            problem(path, "Cada passo é um objeto com uma única ação. Ações: " + new java.util.TreeSet<>(ScenarioFormat.STEPS.keySet()));
            return;
        }
        String action = e.getAsJsonObject().keySet().iterator().next();
        JsonElement body = e.getAsJsonObject().get(action);
        String p = path + "." + action;
        List<String> fields = ScenarioFormat.STEPS.get(action);
        if (fields == null) {
            problem(path, "Ação desconhecida '" + action + "'. Ações: " + new java.util.TreeSet<>(ScenarioFormat.STEPS.keySet()));
            return;
        }
        switch (action) {
            case "wait" -> {
                if (isInt(body)) {
                    if (body.getAsInt() < 1) problem(p, "Deve ser um número positivo de ticks.");
                    return;
                }
            }
            case "assert" -> {
                validateConditions(body, p);
                return;
            }
            case "command", "note" -> {
                if (!isString(body)) problem(p, "Deve ser um texto.");
                return;
            }
            default -> { }
        }
        if (body.isJsonNull() && fields.stream().noneMatch(f -> f.startsWith("!"))) return; // ex.: "- gui_close:"
        if (!body.isJsonObject()) {
            problem(p, "Deve ser um objeto com os campos " + fields);
            return;
        }
        JsonObject o = body.getAsJsonObject();
        for (String f : fields) {
            String name = f.startsWith("!") ? f.substring(1) : f;
            if (f.startsWith("!") && !o.has(name)) problem(p + "." + name, "Obrigatório.");
        }
        for (String k : o.keySet()) {
            if (!fields.contains(k) && !fields.contains("!" + k)) problem(p + "." + k, "Campo desconhecido. Permitidos: " + clean(fields));
        }
        for (String k : ScenarioFormat.POS_KEYS) {
            if (o.has(k) && !isIntArrayOrVar(o.get(k))) problem(p + "." + k, "Deve ser [x, y, z] (relativo à arena).");
        }
        for (String k : List.of("count", "slot", "amount", "expect", "ticks", "within_ticks", "for_ticks")) {
            if (o.has(k) && !isIntOrVar(o.get(k))) problem(p + "." + k, "Deve ser inteiro.");
        }
        for (String k : List.of("block", "item", "name", "action")) {
            if (o.has(k) && !isString(o.get(k))) problem(p + "." + k, "Deve ser texto.");
        }
        if (o.has("args") && !o.get("args").isJsonObject()) problem(p + ".args", "Deve ser um objeto (argumentos da ação).");
        if (o.has("side") && (!isString(o.get("side")) || !ScenarioFormat.SIDES.contains(o.get("side").getAsString()))) {
            problem(p + ".side", "Lado inválido. Use " + ScenarioFormat.SIDES);
        }
        if (o.has("face") && (!isString(o.get("face")) || !ScenarioFormat.SIDES.subList(0, 6).contains(o.get("face").getAsString()))) {
            problem(p + ".face", "Face inválida. Use " + ScenarioFormat.SIDES.subList(0, 6));
        }
        if (o.has("that")) validateConditions(o.get("that"), p + ".that");
        if (o.has("mode") && (!isString(o.get("mode")) || !ScenarioFormat.GUI_CLICK_MODES.contains(o.get("mode").getAsString()))) {
            problem(p + ".mode", "Modo inválido. Use " + ScenarioFormat.GUI_CLICK_MODES);
        }
        for (String k : List.of("button", "id")) {
            if (o.has(k) && !isIntOrVar(o.get(k))) problem(p + "." + k, "Deve ser inteiro.");
        }
        if (o.has("accepted") && !(o.get("accepted").isJsonPrimitive() && o.get("accepted").getAsJsonPrimitive().isBoolean())) {
            problem(p + ".accepted", "Deve ser true/false.");
        }
        if (o.has("inventory")) {
            JsonElement inv = o.get("inventory");
            if (!inv.isJsonArray()) problem(p + ".inventory", "Deve ser uma lista de {item, count?, slot?}.");
            else for (int i = 0; i < inv.getAsJsonArray().size(); i++) {
                JsonElement it = inv.getAsJsonArray().get(i);
                String ip = p + ".inventory[" + i + "]";
                if (!it.isJsonObject() || !it.getAsJsonObject().has("item") || !isString(it.getAsJsonObject().get("item"))) {
                    problem(ip, "Deve ser {item: mod:id, count?, slot?}.");
                    continue;
                }
                for (String k : it.getAsJsonObject().keySet()) {
                    if (!List.of("item", "count", "slot").contains(k)) problem(ip + "." + k, "Campo desconhecido. Permitidos: [item, count, slot]");
                    else if (!k.equals("item") && !isIntOrVar(it.getAsJsonObject().get(k))) problem(ip + "." + k, "Deve ser inteiro.");
                }
            }
        }
    }

    private void validateConditions(JsonElement e, String path) {
        if (e.isJsonArray()) {
            if (e.getAsJsonArray().isEmpty()) problem(path, "Lista de condições vazia.");
            for (int i = 0; i < e.getAsJsonArray().size(); i++) validateCondition(e.getAsJsonArray().get(i), path + "[" + i + "]");
        } else {
            validateCondition(e, path);
        }
    }

    private void validateCondition(JsonElement e, String path) {
        if (!e.isJsonObject()) {
            problem(path, "Condição deve ser um objeto com uma família: " + ScenarioFormat.CONDITION_FAMILIES);
            return;
        }
        JsonObject o = e.getAsJsonObject();
        String family = null;
        for (String k : o.keySet()) {
            if (k.equals("not")) {
                if (!o.get(k).isJsonPrimitive() || !o.get(k).getAsJsonPrimitive().isBoolean()) problem(path + ".not", "Deve ser true/false.");
            } else if (ScenarioFormat.CONDITION_FAMILIES.contains(k)) {
                if (family != null) problem(path, "Uma condição tem uma única família (achei " + family + " e " + k + ").");
                family = k;
            } else {
                problem(path + "." + k, "Família desconhecida. Use " + ScenarioFormat.CONDITION_FAMILIES);
            }
        }
        if (family == null) {
            if (problems.stream().noneMatch(pr -> pr.path().startsWith(path))) problem(path, "Condição sem família.");
            return;
        }
        String fp = path + "." + family;
        if (!o.get(family).isJsonObject()) {
            problem(fp, "Deve ser um objeto.");
            return;
        }
        JsonObject c = o.getAsJsonObject(family);
        for (String k : ScenarioFormat.POS_KEYS) {
            if (c.has(k) && !isIntArrayOrVar(c.get(k))) problem(fp + "." + k, "Deve ser [x, y, z].");
        }
        for (String k : ScenarioFormat.NUMBER_KEYS) {
            if (c.has(k) && !(isNumberOrVar(c.get(k)) || ((family.equals("nbt") || family.equals("inspector")) && k.equals("equals")))) problem(fp + "." + k, "Deve ser numérico.");
        }
        boolean needsPos = !family.equals("logs") && !family.equals("entities") && !family.equals("gui");
        if (needsPos && !c.has("pos")) problem(fp + ".pos", "Obrigatório.");
        if (family.equals("entities") && !c.has("pos") && !(c.has("from") && c.has("to"))) problem(fp, "Informe pos (+radius) ou from + to.");
        if (family.equals("energy") && ScenarioFormat.NUMBER_KEYS.stream().noneMatch(c::has)) {
            problem(fp, "Informe equals/min/max/less_than/greater_than.");
        }
        List<String> allowed = new ArrayList<>(ScenarioFormat.CONDITION_FIELDS.get(family));
        if (!family.equals("block")) allowed.addAll(ScenarioFormat.NUMBER_KEYS);
        for (String k : c.keySet()) {
            if (!allowed.contains(k)) problem(fp + "." + k, "Campo desconhecido. Permitidos: " + allowed);
        }
        if (family.equals("gui")) {
            int targets = (c.has("slot") ? 1 : 0) + (c.has("data") ? 1 : 0) + (c.has("carried") ? 1 : 0);
            if (targets > 1) problem(fp, "Use apenas um de slot, carried ou data.");
            if (c.has("data") && ScenarioFormat.NUMBER_KEYS.stream().noneMatch(c::has)) problem(fp, "gui.data exige equals/min/max/less_than/greater_than.");
        }
        if (family.equals("nbt") && !c.has("path")) problem(fp + ".path", "Obrigatório (ex.: items.stacks[0].count).");
        if (family.equals("inspector") && !c.has("field")) problem(fp + ".field", "Obrigatório (campo do inspetor, ex.: progress).");
    }

    // ------------------------------------------------------------------ expansão de parâmetros

    private List<JsonObject> expand(JsonObject sc, String source) {
        JsonObject base = sc.deepCopy();
        JsonArray params = base.has("parameters") ? base.remove("parameters").getAsJsonArray() : null;
        normalize(base, source);
        List<JsonObject> out = new ArrayList<>();
        if (params == null) {
            checkVars(base, "", Map.of());
            out.add(base);
            return out;
        }
        String id = base.get("id").getAsString();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < params.size(); i++) {
            JsonObject row = params.get(i).getAsJsonObject();
            Map<String, JsonElement> vars = new HashMap<>();
            row.entrySet().forEach(en -> vars.put(en.getKey(), en.getValue()));
            JsonObject inst = (JsonObject) substitute(base, vars, "parameters[" + i + "]");
            String suffix = row.has("name") && row.get("name").isJsonPrimitive()
                    ? row.get("name").getAsString().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]+", "_")
                    : String.valueOf(i + 1);
            if (!seen.add(suffix)) problem("parameters[" + i + "].name", "Nome repetido: " + suffix);
            inst.addProperty("id", id + "/" + suffix);
            inst.addProperty("base_id", id);
            inst.add("parameters", row);
            out.add(inst);
        }
        return out;
    }

    private void normalize(JsonObject sc, String source) {
        if (source != null) sc.addProperty("source", source);
        if (!sc.has("arena")) sc.add("arena", new JsonObject());
        JsonObject arena = sc.getAsJsonObject("arena");
        if (!arena.has("size") && !arena.has("structure")) {
            JsonArray size = new JsonArray();
            ScenarioFormat.DEFAULT_ARENA.forEach(size::add);
            arena.add("size", size);
        }
        if (!sc.has("timeout_ticks")) sc.addProperty("timeout_ticks", ScenarioFormat.DEFAULT_TIMEOUT);
        if (!sc.has("setup")) sc.add("setup", new JsonArray());
        // "- gui_close:" chega como corpo nulo, que o Gson descarta ao serializar: normaliza para {}.
        for (String section : List.of("setup", "steps")) {
            if (!sc.has(section) || !sc.get(section).isJsonArray()) continue;
            for (JsonElement step : sc.getAsJsonArray(section)) {
                if (!step.isJsonObject()) continue;
                for (var en : step.getAsJsonObject().entrySet()) {
                    if (en.getValue().isJsonNull()) en.setValue(new JsonObject());
                }
            }
        }
    }

    private JsonElement substitute(JsonElement e, Map<String, JsonElement> vars, String rowPath) {
        if (e.isJsonObject()) {
            JsonObject o = new JsonObject();
            e.getAsJsonObject().entrySet().forEach(en -> o.add(en.getKey(), substitute(en.getValue(), vars, rowPath)));
            return o;
        }
        if (e.isJsonArray()) {
            JsonArray a = new JsonArray();
            e.getAsJsonArray().forEach(x -> a.add(substitute(x, vars, rowPath)));
            return a;
        }
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            String s = e.getAsString();
            Matcher whole = VAR.matcher(s);
            if (whole.matches()) {
                JsonElement v = vars.get(whole.group(1));
                if (v == null) {
                    problem(rowPath, "Variável não definida nesta linha: ${" + whole.group(1) + "}");
                    return e;
                }
                return v.deepCopy();
            }
            Matcher m = VAR.matcher(s);
            StringBuilder sb = new StringBuilder();
            while (m.find()) {
                JsonElement v = vars.get(m.group(1));
                if (v == null) problem(rowPath, "Variável não definida nesta linha: ${" + m.group(1) + "}");
                m.appendReplacement(sb, Matcher.quoteReplacement(v == null ? m.group() : v.getAsString()));
            }
            m.appendTail(sb);
            return new JsonPrimitive(sb.toString());
        }
        return e;
    }

    private void checkVars(JsonElement e, String path, Map<String, JsonElement> vars) {
        if (e.isJsonObject()) e.getAsJsonObject().entrySet().forEach(en -> checkVars(en.getValue(), path.isEmpty() ? en.getKey() : path + "." + en.getKey(), vars));
        else if (e.isJsonArray()) {
            for (int i = 0; i < e.getAsJsonArray().size(); i++) checkVars(e.getAsJsonArray().get(i), path + "[" + i + "]", vars);
        } else if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() && VAR.matcher(e.getAsString()).find()) {
            problem(path, "Usa ${...} mas o cenário não tem 'parameters'.");
        }
    }

    // ------------------------------------------------------------------ tipos

    private static boolean isString(JsonElement e) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString();
    }

    private static boolean isVar(JsonElement e) {
        return isString(e) && VAR.matcher(e.getAsString()).matches();
    }

    private static boolean isInt(JsonElement e) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return false;
        double d = e.getAsDouble();
        return d == Math.rint(d);
    }

    private static boolean isIntOrVar(JsonElement e) {
        return isInt(e) || isVar(e);
    }

    private static boolean isNumberOrVar(JsonElement e) {
        return (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) || isVar(e);
    }

    private static boolean isIntArray(JsonElement e, int size) {
        if (!e.isJsonArray() || e.getAsJsonArray().size() != size) return false;
        for (JsonElement x : e.getAsJsonArray()) if (!isInt(x)) return false;
        return true;
    }

    private static boolean isIntArrayOrVar(JsonElement e) {
        if (isVar(e)) return true;
        if (!e.isJsonArray() || e.getAsJsonArray().size() != 3) return false;
        for (JsonElement x : e.getAsJsonArray()) if (!isIntOrVar(x)) return false;
        return true;
    }

    private static boolean isStringArray(JsonElement e) {
        if (!e.isJsonArray()) return false;
        for (JsonElement x : e.getAsJsonArray()) if (!x.isJsonPrimitive()) return false;
        return true;
    }

    private void optionalString(JsonObject o, String k) {
        if (o.has(k) && !isString(o.get(k))) problem(k, "Deve ser texto.");
    }

    private static List<String> clean(List<String> fields) {
        return fields.stream().map(f -> f.startsWith("!") ? f.substring(1) : f).toList();
    }
}
