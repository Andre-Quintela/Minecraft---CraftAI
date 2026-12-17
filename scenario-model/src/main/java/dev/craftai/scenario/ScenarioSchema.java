package dev.craftai.scenario;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * JSON Schema (draft 2020-12) do formato de cenário v1, gerado a partir de {@link ScenarioFormat} — a mesma fonte do
 * validador. Serve ao editor (yaml-language-server: {@code # yaml-language-server: $schema=...}) e ao agente
 * (Resource MCP {@code craftai://scenario-schema}). O validador ({@link ScenarioCompiler}) continua sendo a autoridade:
 * ele dá linha e caminho e checa regras que o schema não expressa (ids, variáveis de {@code parameters}, limites).
 */
public final class ScenarioSchema {
    public static final String ID = "urn:craftai:scenario:v1";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static final Set<String> INT_FIELDS = Set.of("count", "slot", "amount", "expect", "ticks", "within_ticks",
            "for_ticks", "button", "id", "tank", "data");
    private static final Set<String> BOOL_FIELDS = Set.of("sneak", "accepted", "air", "empty", "open", "carried", "missing");

    private ScenarioSchema() {}

    public static String json() {
        return GSON.toJson(generate()) + "\n";
    }

    public static JsonObject generate() {
        JsonObject root = new JsonObject();
        root.addProperty("$schema", "https://json-schema.org/draft/2020-12/schema");
        root.addProperty("$id", ID);
        root.addProperty("title", "Cenário CraftAI v" + ScenarioFormat.VERSION);
        root.addProperty("description", "Cenário declarativo de teste do CraftAI (vault: Modelo de Cenário). Posições são relativas "
                + "à arena; y = 0 é o piso. Valide com scenario_validate (linha e caminho dos erros).");
        root.addProperty("type", "object");
        root.add("required", strings(List.of("craftai", "id", "steps")));
        root.addProperty("additionalProperties", false);

        JsonObject props = new JsonObject();
        props.add("craftai", obj("const", ScenarioFormat.VERSION, "description", "Versão do formato"));
        props.add("id", obj("type", "string", "pattern", "^" + ScenarioFormat.ID.pattern() + "$",
                "description", "Id único, ex.: meumod:maquina/processa"));
        props.add("title", obj("type", "string"));
        props.add("description", obj("type", "string"));
        props.add("spec", obj("type", "string", "description", "Spec de feature, ex.: docs/features/maquina.md"));
        props.add("covers", obj("type", "array", "items", obj("type", "string", "pattern", "^R\\d+$"),
                "description", "Regras da spec cobertas (R1, R2...)"));
        props.add("tags", obj("type", "array", "items", obj("type", "string")));
        props.add("timeout_ticks", obj("type", "integer", "minimum", 1, "default", ScenarioFormat.DEFAULT_TIMEOUT));
        JsonObject arena = obj("type", "object", "additionalProperties", false,
                "description", "size [x,y,z] (máx. " + ScenarioFormat.MAX_ARENA + ") OU structure ns:caminho");
        JsonObject arenaProps = new JsonObject();
        arenaProps.add("size", obj("type", "array", "items", obj("type", "integer", "minimum", 1, "maximum", ScenarioFormat.MAX_ARENA),
                "minItems", 3, "maxItems", 3));
        arenaProps.add("structure", obj("type", "string", "pattern", "^" + ScenarioFormat.ID.pattern() + "$"));
        arena.add("properties", arenaProps);
        props.add("arena", arena);
        props.add("setup", obj("type", "array", "items", ref("step")));
        props.add("steps", obj("type", "array", "items", ref("step"), "minItems", 1));
        props.add("parameters", obj("type", "array", "items", obj("type", "object"),
                "description", "Cada linha vira uma instância id/<name>; ${var} é substituído nos passos"));
        root.add("properties", props);

        JsonObject defs = new JsonObject();
        defs.add("var", obj("type", "string", "pattern", "^\\$\\{[A-Za-z_][A-Za-z0-9_]*\\}$"));
        defs.add("int", obj("anyOf", array(obj("type", "integer"), ref("var"))));
        defs.add("number", obj("anyOf", array(obj("type", "number"), ref("var"))));
        defs.add("pos", obj("anyOf", array(obj("type", "array", "items", ref("int"), "minItems", 3, "maxItems", 3), ref("var")),
                "description", "[x, y, z] relativo à arena"));
        defs.add("conditions", obj("anyOf", array(ref("condition"), obj("type", "array", "items", ref("condition"), "minItems", 1))));
        defs.add("condition", condition());
        defs.add("step", steps(defs));
        root.add("$defs", defs);
        return root;
    }

    private static JsonObject steps(JsonObject defs) {
        JsonArray variants = new JsonArray();
        for (Map.Entry<String, List<String>> en : new TreeMap<>(ScenarioFormat.STEPS).entrySet()) {
            String action = en.getKey();
            JsonObject body = switch (action) {
                case "wait" -> obj("anyOf", array(ref("int"), fields(en.getValue())));
                case "assert" -> ref("conditions");
                case "command", "note" -> obj("type", "string");
                default -> en.getValue().stream().noneMatch(f -> f.startsWith("!"))
                        ? obj("anyOf", array(obj("type", "null"), fields(en.getValue())))
                        : fields(en.getValue());
            };
            String defName = "step_" + action;
            defs.add(defName, body);
            JsonObject p = new JsonObject();
            p.add(action, ref(defName));
            variants.add(obj("type", "object", "required", strings(List.of(action)), "properties", p, "additionalProperties", false));
        }
        return obj("oneOf", variants, "description", "Um passo = objeto com exatamente uma ação");
    }

    private static JsonObject fields(List<String> fields) {
        JsonObject props = new JsonObject();
        JsonArray required = new JsonArray();
        for (String f : fields) {
            String name = f.startsWith("!") ? f.substring(1) : f;
            if (f.startsWith("!")) required.add(name);
            props.add(name, fieldSchema(name));
        }
        JsonObject o = obj("type", "object", "properties", props, "additionalProperties", false);
        if (!required.isEmpty()) o.add("required", required);
        return o;
    }

    private static JsonObject fieldSchema(String name) {
        if (ScenarioFormat.POS_KEYS.contains(name)) return ref("pos");
        if (INT_FIELDS.contains(name)) return ref("int");
        if (BOOL_FIELDS.contains(name)) return obj("type", "boolean");
        return switch (name) {
            case "that" -> ref("conditions");
            case "args" -> obj("type", "object", "description", "Argumentos da ação do inspetor");
            case "side" -> obj("enum", strings(ScenarioFormat.SIDES));
            case "face" -> obj("enum", strings(ScenarioFormat.SIDES.subList(0, 6)));
            case "mode" -> obj("enum", strings(ScenarioFormat.GUI_CLICK_MODES));
            case "inventory" -> {
                JsonObject p = new JsonObject();
                p.add("item", obj("type", "string"));
                p.add("count", ref("int"));
                p.add("slot", ref("int"));
                yield obj("type", "array", "items", obj("type", "object", "required", strings(List.of("item")), "properties", p,
                        "additionalProperties", false));
            }
            default -> obj("type", "string");
        };
    }

    private static JsonObject condition() {
        JsonArray variants = new JsonArray();
        for (String family : ScenarioFormat.CONDITION_FAMILIES) {
            JsonObject props = new JsonObject();
            for (String f : ScenarioFormat.CONDITION_FIELDS.get(family)) {
                props.add(f, switch (f) {
                    case "properties" -> obj("type", "object", "additionalProperties", obj("type", "string"));
                    case "level" -> obj("enum", strings(List.of("ERROR", "WARN")));
                    case "type", "item", "is", "path", "regex", "fluid", "field" -> obj("type", "string");
                    case "radius" -> ref("number");
                    default -> fieldSchema(f);
                });
            }
            if (!family.equals("block")) {
                for (String k : ScenarioFormat.NUMBER_KEYS) {
                    props.add(k, family.equals("nbt") && k.equals("equals") ? obj("type", List.of("number", "string"))
                            : family.equals("inspector") && k.equals("equals") ? obj("type", List.of("number", "string", "boolean")) : ref("number"));
                }
            }
            JsonObject body = obj("type", "object", "properties", props, "additionalProperties", false);
            boolean needsPos = !family.equals("logs") && !family.equals("entities") && !family.equals("gui");
            if (needsPos) body.add("required", strings(family.equals("nbt") ? List.of("pos", "path")
                    : family.equals("inspector") ? List.of("pos", "field") : List.of("pos")));
            JsonObject p = new JsonObject();
            p.add(family, body);
            p.add("not", obj("type", "boolean"));
            variants.add(obj("type", "object", "required", strings(List.of(family)), "properties", p, "additionalProperties", false));
        }
        return obj("oneOf", variants, "description", "Condição tipada: exatamente uma família; \"not\": true inverte");
    }

    // ------------------------------------------------------------------ utilidades

    private static JsonObject ref(String def) {
        return obj("$ref", "#/$defs/" + def);
    }

    private static JsonArray strings(List<String> values) {
        JsonArray a = new JsonArray();
        values.forEach(a::add);
        return a;
    }

    private static JsonArray array(JsonObject... items) {
        JsonArray a = new JsonArray();
        for (JsonObject o : items) a.add(o);
        return a;
    }

    private static JsonObject obj(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i < kv.length; i += 2) {
            String k = (String) kv[i];
            Object v = kv[i + 1];
            if (v instanceof String s) o.addProperty(k, s);
            else if (v instanceof Number n) o.addProperty(k, n);
            else if (v instanceof Boolean b) o.addProperty(k, b);
            else if (v instanceof com.google.gson.JsonElement e) o.add(k, e);
            else if (v instanceof List<?> l) {
                JsonArray a = new JsonArray();
                l.forEach(x -> a.add(String.valueOf(x)));
                o.add(k, a);
            } else throw new IllegalArgumentException(k);
        }
        return o;
    }
}
