package dev.craftai.scenario;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Vocabulário do formato de cenário v1 (vault: Modelo de Cenário). Fonte única para validador e intérprete. */
public final class ScenarioFormat {
    public static final int VERSION = 1;
    public static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    public static final int MAX_ARENA = 48;
    public static final int DEFAULT_TIMEOUT = 1200;
    public static final List<Integer> DEFAULT_ARENA = List.of(5, 4, 5);

    public static final List<String> TOP_LEVEL = List.of("craftai", "id", "title", "description", "spec", "covers",
            "arena", "timeout_ticks", "setup", "steps", "parameters", "tags");

    /** Passos e os campos permitidos (os obrigatórios vêm primeiro e são marcados com '!'). */
    public static final Map<String, List<String>> STEPS = Map.ofEntries(
            Map.entry("set_block", List.of("!pos", "!block")),
            Map.entry("fill", List.of("!from", "!to", "!block")),
            Map.entry("insert", List.of("!pos", "!item", "count", "side", "slot", "expect")),
            Map.entry("extract", List.of("!pos", "item", "count", "side", "slot", "expect")),
            Map.entry("energy_insert", List.of("!pos", "!amount", "side", "expect")),
            Map.entry("energy_extract", List.of("!pos", "!amount", "side", "expect")),
            Map.entry("use", List.of("!pos", "item", "count", "face", "sneak")),
            Map.entry("break", List.of("!pos", "item")),
            Map.entry("gui_open", List.of("!pos", "inventory")),
            Map.entry("gui_click", List.of("!slot", "mode", "button")),
            Map.entry("gui_button", List.of("!id", "accepted")),
            Map.entry("gui_close", List.of()),
            Map.entry("reload", List.of("!pos")),
            Map.entry("inspector_action", List.of("!pos", "!action", "args")),
            Map.entry("wait", List.of("!ticks")),
            Map.entry("assert", List.of()),
            Map.entry("assert_eventually", List.of("!within_ticks", "!that")),
            Map.entry("assert_never", List.of("!for_ticks", "!that")),
            Map.entry("stable", List.of("!for_ticks", "!that")),
            Map.entry("command", List.of()),
            Map.entry("screenshot", List.of("name", "from", "look_at")),
            Map.entry("note", List.of()));

    public static final List<String> CONDITION_FAMILIES = List.of("block", "inventory", "energy", "fluid", "entities", "nbt", "logs", "gui", "inspector");
    /** Campos de cada família de condição (além de NUMBER_KEYS, aceitos em todas exceto block). */
    public static final Map<String, List<String>> CONDITION_FIELDS = Map.ofEntries(
            Map.entry("inspector", List.of("pos", "field")),
            Map.entry("block", List.of("pos", "is", "properties", "air")),
            Map.entry("inventory", List.of("pos", "side", "slot", "item", "empty")),
            Map.entry("energy", List.of("pos", "side")),
            Map.entry("fluid", List.of("pos", "side", "tank", "fluid", "empty")),
            Map.entry("entities", List.of("pos", "radius", "from", "to", "type", "item")),
            Map.entry("nbt", List.of("pos", "path", "missing")),
            Map.entry("logs", List.of("level", "regex")),
            Map.entry("gui", List.of("open", "type", "slot", "carried", "data", "item", "empty")));

    public static final List<String> GUI_CLICK_MODES = List.of("pickup", "quick_move", "swap", "throw", "pickup_all", "clone", "quick_craft");
    public static final List<String> NUMBER_KEYS = List.of("equals", "min", "max", "less_than", "greater_than");
    public static final List<String> POS_KEYS = List.of("pos", "from", "to", "look_at", "origin");
    public static final List<String> SIDES = List.of("up", "down", "north", "south", "east", "west", "none");

    private ScenarioFormat() {}
}
