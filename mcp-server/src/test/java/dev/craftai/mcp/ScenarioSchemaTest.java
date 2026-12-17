package dev.craftai.mcp;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import dev.craftai.scenario.ScenarioSchema;
import io.modelcontextprotocol.json.schema.JsonSchemaValidator;
import io.modelcontextprotocol.json.schema.jackson3.DefaultJsonSchemaValidator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/** O JSON Schema gerado é válido e aceita os cenários reais do mod de exemplo (e recusa erros típicos). */
class ScenarioSchemaTest {
    private static final JsonSchemaValidator VALIDATOR = new DefaultJsonSchemaValidator();

    @SuppressWarnings("unchecked")
    private static Map<String, Object> schema() {
        return new Gson().fromJson(ScenarioSchema.json(), Map.class);
    }

    private static Object yaml(String text) {
        return new Yaml().load(text);
    }

    @Test
    void schemaIsValidAndAcceptsExampleScenarios() throws IOException {
        Map<String, Object> schema = schema();
        JsonSchemaValidator.ValidationResponse self = VALIDATOR.validateSchema(schema);
        assertTrue(self.valid(), self.errorMessage());
        Path dir = Path.of("..", "example-mod", "src", "craftai", "scenarios");
        List<Path> files;
        try (Stream<Path> s = Files.walk(dir)) {
            files = s.filter(p -> p.toString().endsWith(".yaml")).toList();
        }
        assertFalse(files.isEmpty(), "nenhum cenário em " + dir.toAbsolutePath());
        for (Path f : files) {
            JsonSchemaValidator.ValidationResponse r = VALIDATOR.validate(schema, yaml(Files.readString(f)));
            assertTrue(r.valid(), f + ": " + r.errorMessage());
        }
    }

    @Test
    void schemaRejectsTypicalMistakes() {
        Map<String, Object> schema = schema();
        String[] bad = {
                "craftai: 1\nid: a:b\nsteps:\n  - explode: {}\n",
                "craftai: 1\nid: a:b\nsteps:\n  - insert: { pos: [1, 2], item: x }\n",
                "craftai: 1\nid: a:b\nsteps:\n  - gui_click: { slot: 1, mode: shift }\n",
                "craftai: 1\nid: a:b\nsteps:\n  - assert: { energy: { pos: [0, 0, 0], equal: 3 } }\n",
                "craftai: 1\nid: a:b\nsteps:\n  - assert: { energy: { pos: [0,0,0], min: 1 }, block: { pos: [0,0,0] } }\n",
                "craftai: 1\nid: Meu Mod\nsteps:\n  - wait: 1\n",
        };
        for (String b : bad) {
            assertFalse(VALIDATOR.validate(schema, yaml(b)).valid(), b);
        }
        String ok = "craftai: 1\nid: a:b\nsteps:\n  - gui_close:\n  - wait: 5\n  - wait: { ticks: \"${t}\" }\n"
                + "  - assert: [ { gui: { open: false } }, { logs: { level: ERROR }, not: false } ]\n";
        JsonSchemaValidator.ValidationResponse r = VALIDATOR.validate(schema, yaml(ok));
        assertTrue(r.valid(), r.errorMessage());
    }
}
