package dev.craftai.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

class ScenarioCompilerTest {
    static final String CRUSHER = """
            craftai: 1
            id: craftai_example:crusher/basic
            title: Triturador processa 1 minério em 2 pós
            covers: [R1, R2]
            arena: { size: [5, 3, 5] }
            setup:
              - set_block: { pos: [2, 1, 2], block: "craftai_example:crusher" }
              - set_block: { pos: [3, 1, 2], block: craftai_example:creative_generator }
            steps:
              - insert: { pos: [2, 1, 2], item: minecraft:raw_iron, count: 1, expect: 1 }
              - assert_eventually:
                  within_ticks: 220
                  that: { inventory: { pos: [2, 1, 2], slot: 1, item: craftai_example:iron_dust, equals: 2 } }
              - assert: [ { energy: { pos: [2, 1, 2], min: 1 } }, { logs: { level: ERROR } } ]
            """;

    @Test
    void compilaCenarioValidoComPadroes() {
        ScenarioCompiler.Result r = ScenarioCompiler.compile(CRUSHER, "crusher.yaml");
        assertTrue(r.ok(), () -> r.problems().toString());
        assertEquals(1, r.scenarios().size());
        JsonObject s = r.scenarios().get(0);
        assertEquals("craftai_example:crusher/basic", s.get("id").getAsString());
        assertEquals(1200, s.get("timeout_ticks").getAsInt());
        assertEquals(3, s.getAsJsonArray("steps").size());
        assertEquals("crusher.yaml", s.get("source").getAsString());
    }

    @Test
    void reportaErrosComLinhaECaminho() {
        String bad = """
                craftai: 1
                id: Meu Mod
                steps:
                  - insert: { pos: [1, 2], item: minecraft:dirt, cont: 3 }
                  - explode: {}
                  - assert: { inventory: { slot: 0 } }
                """;
        ScenarioCompiler.Result r = ScenarioCompiler.compile(bad, "x.yaml");
        assertFalse(r.ok());
        String all = r.problems().toString();
        assertTrue(all.contains("linha 2, id"), all);
        assertTrue(all.contains("steps[0].insert.pos"), all);
        assertTrue(all.contains("steps[0].insert.cont: Campo desconhecido"), all);
        assertTrue(all.contains("linha 5, steps[1]: Ação desconhecida 'explode'"), all);
        assertTrue(all.contains("steps[2].assert.inventory.pos: Obrigatório"), all);
    }

    @Test
    void expandeParametros() {
        String p = """
                craftai: 1
                id: craftai_example:crusher/recipes
                parameters:
                  - { name: Ferro, input: minecraft:raw_iron, output: craftai_example:iron_dust }
                  - { input: minecraft:raw_gold, output: craftai_example:gold_dust }
                steps:
                  - insert: { pos: [2, 1, 2], item: "${input}" }
                  - assert: { inventory: { pos: [2, 1, 2], item: "${output}", equals: 2 } }
                """;
        ScenarioCompiler.Result r = ScenarioCompiler.compile(p, null);
        assertTrue(r.ok(), () -> r.problems().toString());
        assertEquals(2, r.scenarios().size());
        assertEquals("craftai_example:crusher/recipes/ferro", r.scenarios().get(0).get("id").getAsString());
        assertEquals("craftai_example:crusher/recipes/2", r.scenarios().get(1).get("id").getAsString());
        assertEquals("minecraft:raw_gold", r.scenarios().get(1).getAsJsonArray("steps").get(0).getAsJsonObject()
                .getAsJsonObject("insert").get("item").getAsString());
    }

    @Test
    void variavelSemParametrosEhErro() {
        String p = """
                craftai: 1
                id: a:b
                steps:
                  - wait: 5
                  - note: "item ${x}"
                """;
        ScenarioCompiler.Result r = ScenarioCompiler.compile(p, null);
        assertFalse(r.ok());
        assertTrue(r.problems().toString().contains("não tem 'parameters'"));
    }

    @Test
    void yamlInvalidoTemLinha() {
        ScenarioCompiler.Result r = ScenarioCompiler.compile("craftai: 1\nid: [a\n", null);
        assertFalse(r.ok());
        assertTrue(r.problems().get(0).line() > 0, r.problems().toString());
    }

    @Test
    void validaPassosECondicoesDeGui() {
        String ok = """
                craftai: 1
                id: craftai_example:crusher/gui
                arena: { size: [3, 3, 3] }
                steps:
                  - set_block: { pos: [1, 1, 1], block: craftai_example:crusher }
                  - gui_open: { pos: [1, 1, 1], inventory: [ { item: minecraft:raw_iron, count: 3 } ] }
                  - gui_click: { slot: 29, mode: quick_move }
                  - gui_button: { id: 0, accepted: false }
                  - assert: [ { gui: { slot: 0, item: minecraft:raw_iron, equals: 3 } }, { gui: { data: 1, equals: 200 } } ]
                  - gui_close:
                  - assert: { gui: { open: false } }
                """;
        ScenarioCompiler.Result r = ScenarioCompiler.compile(ok, "gui.yaml");
        assertTrue(r.ok(), () -> r.problems().toString());
        JsonObject close = r.scenarios().get(0).getAsJsonArray("steps").get(5).getAsJsonObject();
        assertTrue(close.get("gui_close").isJsonObject(), close::toString); // corpo nulo normalizado para {}

        String bad = """
                craftai: 1
                id: craftai_example:crusher/gui_bad
                steps:
                  - gui_open: { pos: [1, 1, 1], inventory: [ { item: minecraft:raw_iron, qty: 3 } ] }
                  - gui_click: { slot: 2, mode: shift }
                  - gui_button: { id: 0, accepted: sim }
                  - assert: { gui: { slot: 0, data: 1, equals: 2 } }
                  - assert: { gui: { data: 1 } }
                """;
        ScenarioCompiler.Result b = ScenarioCompiler.compile(bad, "gui_bad.yaml");
        assertFalse(b.ok());
        String all = b.problems().toString();
        assertTrue(all.contains("inventory[0].qty: Campo desconhecido"), all);
        assertTrue(all.contains("gui_click.mode: Modo inválido"), all);
        assertTrue(all.contains("gui_button.accepted: Deve ser true/false"), all);
        assertTrue(all.contains("Use apenas um de slot, carried ou data"), all);
        assertTrue(all.contains("gui.data exige"), all);
    }
}
