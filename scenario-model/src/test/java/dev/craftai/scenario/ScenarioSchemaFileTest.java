package dev.craftai.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * O schema publicado em docs/schema/ tem de bater com o gerado a partir de {@link ScenarioFormat}. Para regenerar:
 * {@code ./gradlew :scenario-model:test -Pcraftai.updateSchema=true}.
 */
class ScenarioSchemaFileTest {
    private static final Path FILE = Path.of("..", "docs", "schema", "scenario-v1.schema.json");

    @Test
    void publishedSchemaIsUpToDate() throws IOException {
        String generated = ScenarioSchema.json();
        if (Boolean.getBoolean("craftai.updateSchema") || !Files.exists(FILE)) {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, generated);
        }
        assertEquals(generated, Files.readString(FILE).replace("\r\n", "\n"),
                "docs/schema/scenario-v1.schema.json desatualizado: rode ./gradlew :scenario-model:test -Pcraftai.updateSchema=true");
    }
}
