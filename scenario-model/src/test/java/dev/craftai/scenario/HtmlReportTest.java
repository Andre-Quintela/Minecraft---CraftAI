package dev.craftai.scenario;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;

class HtmlReportTest {

    @Test
    void rendersFailureWithEvidenceAndEscapes() {
        JsonObject failed = JsonParser.parseString("""
                {"id":"mod:x/<script>","status":"failed","ticks":20,"message":"esperado 2 <b>","covers":["R1"],
                 "failedStep":{"section":"steps","index":3,"action":"assert","tick":20,
                   "results":[{"passed":false,"kind":"inventory","expected":{"equals":2},"actual":{"count":1}}]},
                 "steps":[{"section":"setup","index":0,"action":"set_block","status":"passed","tick":0}],
                 "evidence":{"gameTime":99,"logs":[{"gameTime":98,"level":"ERROR","logger":"mod","message":"boom","exception":"NPE at x"}],
                   "blocks":[{"pos":[1,1,1],"block":"mod:m","nbt":"{a:1}"}],"blocksTotal":1,"entities":[]}}
                """).getAsJsonObject();
        JsonObject passed = JsonParser.parseString("{\"id\":\"mod:ok\",\"status\":\"passed\",\"ticks\":5,\"message\":\"ok\"}").getAsJsonObject();
        String html = HtmlReport.render("Teste", List.of(failed, passed));
        assertTrue(html.startsWith("<!DOCTYPE html>"));
        assertFalse(html.contains("<script>"), "id não escapado");
        assertTrue(html.contains("mod:x/&lt;script&gt;"));
        assertTrue(html.contains("FALHOU") && html.contains("PASSOU"));
        assertTrue(html.contains("{&quot;equals&quot;:2}") && html.contains("{&quot;count&quot;:1}"), "esperado × obtido");
        assertTrue(html.contains("NPE at x") && html.contains("mod:m"), "evidências");
        assertTrue(html.contains("<b>1</b> passaram") && html.contains("<b>1</b> falharam"));
    }

    @Test
    void aggregatesRepeatedRunsIntoStability() {
        java.util.List<JsonObject> runs = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) runs.add(JsonParser.parseString("{\"id\":\"m:a\",\"status\":\"passed\"}").getAsJsonObject());
        runs.add(JsonParser.parseString("{\"id\":\"m:a\",\"status\":\"failed\"}").getAsJsonObject());
        for (int i = 0; i < 5; i++) runs.add(JsonParser.parseString("{\"id\":\"m:b\",\"status\":\"passed\"}").getAsJsonObject());
        var st = HtmlReport.stability(runs);
        org.junit.jupiter.api.Assertions.assertArrayEquals(new int[] {5, 1}, st.get("m:a"));
        org.junit.jupiter.api.Assertions.assertArrayEquals(new int[] {5, 0}, st.get("m:b"));
        String html = HtmlReport.render("t", runs);
        org.junit.jupiter.api.Assertions.assertTrue(html.contains("Estabilidade"), html);
        org.junit.jupiter.api.Assertions.assertTrue(html.contains("20.0%") && html.contains("INSTÁVEL (flaky)"), html);
        String single = HtmlReport.render("t", runs.subList(5, 6));
        org.junit.jupiter.api.Assertions.assertTrue(!single.contains("Estabilidade"), single);
    }

    @Test
    void embedsEvidenceScreenshot() {
        JsonObject r = JsonParser.parseString("{\"id\":\"m:a\",\"status\":\"failed\",\"evidence\":{\"gameTime\":5,\"screenshot\":\"m_a.png\"},\"diagnosis\":[{\"kind\":\"partial\",\"message\":\"obtido 1 de 2\"}]}").getAsJsonObject();
        String html = HtmlReport.render("t", java.util.List.of(r));
        org.junit.jupiter.api.Assertions.assertTrue(html.contains("<img class=\"shot\" src=\"m_a.png\""), html);
        org.junit.jupiter.api.Assertions.assertTrue(html.contains("<b>partial:</b> obtido 1 de 2"), html);
    }

    @org.junit.jupiter.api.Test
    void showsChangesSinceLastAction() {
        JsonObject r = JsonParser.parseString("{\"id\":\"m:a\",\"status\":\"failed\",\"evidence\":{\"gameTime\":5,"
                + "\"changesSinceLastAction\":{\"ticks\":200,\"afterStep\":\"steps[1] insert\",\"changedBlocks\":1,\"changes\":[{\"pos\":[1,1,1],\"block\":\"m:crusher\","
                + "\"nbt\":{\"progress\":\"0 → 100\"}}],\"entities\":{\"minecraft:item[m:dust]\":\"+1 (0→1)\"}}}}").getAsJsonObject();
        String html = HtmlReport.render("t", java.util.List.of(r));
        org.junit.jupiter.api.Assertions.assertTrue(html.contains("Mudanças desde a última ação do cenário (1 bloco(s) em 200 ticks, após steps[1] insert)"), html);
        org.junit.jupiter.api.Assertions.assertTrue(html.contains("progress: 0 → 100"), html);
        org.junit.jupiter.api.Assertions.assertTrue(html.contains("<code>minecraft:item[m:dust]</code> +1 (0→1)"), html);
    }
}
