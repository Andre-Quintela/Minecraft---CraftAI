package dev.craftai.mcp;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.craftai.scenario.ScenarioCompiler;
import java.util.List;
import org.junit.jupiter.api.Test;

class DraftGeneratorTest {

    private static JsonObject line(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }

    private static final List<JsonObject> TRACE = List.of(
            line("{seq:1,tool:'time_control',args:{action:'freeze'},result:{frozen:true}}"),
            line("{seq:2,tool:'world_set_blocks',args:{pos:[10,-60,10],block:'mod:machine'},result:{changed:1}}"),
            line("{seq:3,tool:'world_set_blocks',args:{pos:[11,-60,10],block:'mod:generator'},result:{changed:1}}"),
            line("{seq:4,tool:'inventory_insert',args:{pos:[10,-60,10],item:'minecraft:raw_iron',count:3},result:{moved:3}}"),
            line("{seq:5,tool:'wait_ticks',args:{ticks:200},result:{gameTime:200}}"),
            line("{seq:6,tool:'inspect',args:{pos:[10,-60,10]},result:{block:'mod:machine[lit=true]',"
                    + "capabilities:{items:{slots:2,contents:[{slot:1,item:'mod:dust',count:2}]},energy:{amount:50,capacity:100}}}}"),
            line("{seq:7,tool:'check_conditions',args:{conditions:[{energy:{pos:[10,-60,10],min:1}},{energy:{pos:[10,-60,10],equals:999}}]},"
                    + "result:{results:[{passed:true},{passed:false}]}}"),
            line("{seq:8,tool:'player_break',args:{pos:[10,-60,10],item:'minecraft:iron_pickaxe'},error:'TIMEOUT'}"),
            line("{seq:9,tool:'screenshot',args:{from:[100,10,100],lookAt:[10,-60,10]},result:{path:'x.png'}}"));

    @Test
    void generatesValidRelativeDraft() {
        DraftGenerator.Draft d = DraftGenerator.generate(TRACE, "rec-1", "mod:machine/basic", "Básico", "docs/features/m.md", List.of("R1"));
        // A câmera do screenshot (100,10,100) não entra no bounding box.
        assertArrayEquals(new int[] {9, -61, 9}, d.origin());
        assertArrayEquals(new int[] {4, 3, 3}, d.size());
        String y = d.yaml();
        assertTrue(y.contains("setup:\n  - set_block: {\"pos\":[1,1,1],\"block\":\"mod:machine\"}"), y);
        assertTrue(y.contains("  - insert: {\"pos\":[1,1,1],\"item\":\"minecraft:raw_iron\",\"count\":3,\"expect\":3}"), y);
        assertTrue(y.contains("  - wait: 200"), y);
        assertTrue(y.contains("{\"inventory\":{\"pos\":[1,1,1],\"slot\":1,\"item\":\"mod:dust\",\"equals\":2}}"), y);
        assertTrue(y.contains("{\"energy\":{\"pos\":[1,1,1],\"equals\":50}}"), y);
        assertTrue(y.contains("\"properties\":{\"lit\":\"true\"}"), y);
        // Só a condição que passou vira asserção; a que falhou e a chamada com erro viram notas.
        assertTrue(y.contains("  - assert: {\"energy\":{\"pos\":[1,1,1],\"min\":1}}"), y);
        assertTrue(y.lines().filter(l -> l.startsWith("  - ")).noneMatch(l -> l.contains("999")), y);
        assertEquals(2, d.notes().size(), d.notes().toString());

        ScenarioCompiler.Result r = ScenarioCompiler.compile(y, "draft.yaml");
        assertTrue(r.ok(), r.problems().toString());
        assertEquals(300, r.scenarios().get(0).get("timeout_ticks").getAsInt());
    }

    @Test
    void blockConditionParsesStateAndAir() {
        var pos = new com.google.gson.JsonArray();
        assertEquals("mod:x", DraftGenerator.blockCondition(pos, "mod:x[a=b]{nbt:1}").get("is").getAsString());
        assertTrue(DraftGenerator.blockCondition(pos, "minecraft:air").get("air").getAsBoolean());
    }

    @Test
    void convertsGuiActions() {
        List<JsonObject> trace = List.of(
                line("{seq:1,tool:'world_set_blocks',args:{pos:[0,-59,0],block:'mod:machine'},result:{changed:1}}"),
                line("{seq:2,tool:'gui_open',args:{pos:[0,-59,0],inventory:[{item:'minecraft:raw_iron',count:3}]},result:{menu:'mod:machine'}}"),
                line("{seq:3,tool:'gui_click',args:{slot:29,mode:'quick_move'},result:{carried:{item:'minecraft:air',count:0}}}"),
                line("{seq:4,tool:'gui_button',args:{id:2},result:{accepted:false}}"),
                line("{seq:5,tool:'gui_state',args:{},result:{slots:[{slot:0,role:'block',item:'minecraft:raw_iron',count:3},"
                        + "{slot:1,role:'block',item:'minecraft:air',count:0},{slot:30,role:'player',item:'minecraft:dirt',count:5}],data:[0,200]}}"),
                line("{seq:6,tool:'gui_close',args:{},result:{closed:true}}"));
        DraftGenerator.Draft d = DraftGenerator.generate(trace, "rec-2", "mod:machine/gui", "GUI", null, List.of());
        String y = d.yaml();
        assertTrue(y.contains("  - gui_open: {\"pos\":[1,1,1],\"inventory\":[{\"item\":\"minecraft:raw_iron\",\"count\":3}]}"), y);
        assertTrue(y.contains("  - gui_click: {\"slot\":29,\"mode\":\"quick_move\"}"), y);
        assertTrue(y.contains("  - gui_button: {\"id\":2,\"accepted\":false}"), y);
        assertTrue(y.contains("{\"gui\":{\"slot\":0,\"item\":\"minecraft:raw_iron\",\"equals\":3}}"), y);
        assertTrue(y.contains("{\"gui\":{\"slot\":1,\"empty\":true}}"), y);
        assertTrue(y.contains("{\"gui\":{\"data\":1,\"equals\":200}}"), y);
        assertTrue(!y.contains("\"slot\":30,\"item\""), y); // slots do jogador não viram asserção
        assertTrue(y.contains("  - gui_close: {}"), y);
        ScenarioCompiler.Result r = ScenarioCompiler.compile(y, "draft.yaml");
        assertTrue(r.ok(), r.problems().toString());
    }
}
