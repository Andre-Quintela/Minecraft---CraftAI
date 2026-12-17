package dev.craftai.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ApprovalManifestTest {

    @TempDir
    Path dir;

    @Test
    void hashIgnoresLineEndings() {
        assertEquals(ApprovalManifest.hashScenario("a: 1\nb: 2\n"), ApprovalManifest.hashScenario("a: 1\r\nb: 2\r\n"));
        assertTrue(!ApprovalManifest.hashScenario("a: 1\n").equals(ApprovalManifest.hashScenario("a: 2\n")));
    }

    @Test
    void approveSaveLoadAndDetectModification() throws Exception {
        Path file = dir.resolve(ApprovalManifest.FILE);
        ApprovalManifest m = new ApprovalManifest();
        String h = ApprovalManifest.hashScenario("craftai: 1\n");
        m.approve("mod:a", "src/craftai/scenarios/a.yaml", h, Map.of("structure:mod:arena", "abc"), "dev");
        m.save(file);
        assertTrue(Files.readString(file).contains("\"mod:a\""));

        ApprovalManifest loaded = ApprovalManifest.load(file);
        assertEquals(ApprovalManifest.Status.APPROVED, loaded.check("mod:a", h, Map.of("structure:mod:arena", "abc")).status());
        assertEquals(ApprovalManifest.Status.MODIFIED, loaded.check("mod:a", "outro", Map.of("structure:mod:arena", "abc")).status());
        assertEquals(ApprovalManifest.Status.MODIFIED, loaded.check("mod:a", h, Map.of("structure:mod:arena", "xyz")).status());
        assertEquals(ApprovalManifest.Status.MODIFIED, loaded.check("mod:a", h, Map.of()).status());
        assertEquals(ApprovalManifest.Status.UNAPPROVED, loaded.check("mod:b", h, Map.of()).status());
        assertTrue(loaded.revoke("mod:a"));
        assertEquals(ApprovalManifest.Status.UNAPPROVED, loaded.check("mod:a", h, Map.of()).status());
    }

    @Test
    void missingManifestIsEmpty() throws Exception {
        assertTrue(ApprovalManifest.load(dir.resolve("nao-existe.json")).entries().isEmpty());
    }

    @Test
    void parameterizedInstancesShareBaseId() {
        ScenarioCompiler.Result r = ScenarioCompiler.compile("""
                craftai: 1
                id: mod:recipes
                parameters:
                  - { name: a, item: minecraft:dirt }
                  - { name: b, item: minecraft:stone }
                steps:
                  - set_block: { pos: [0, 1, 0], block: "${item}" }
                """, "x.yaml");
        assertTrue(r.ok(), r.problems().toString());
        assertEquals("mod:recipes/a", r.scenarios().get(0).get("id").getAsString());
        assertEquals("mod:recipes", ApprovalManifest.baseId(r.scenarios().get(0)));
        assertEquals("mod:recipes", ApprovalManifest.baseId(r.scenarios().get(1)));
    }
}
