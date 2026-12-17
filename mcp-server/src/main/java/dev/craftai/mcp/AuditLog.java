package dev.craftai.mcp;

import com.google.gson.JsonObject;
import dev.craftai.protocol.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Registro de auditoria de toda chamada de ferramenta (RF-38, RNF-06; vault: Auditoria e Reprodutibilidade). */
final class AuditLog {
    private final Path dir;
    private final String session;

    AuditLog(Path dir, String session) {
        this.dir = dir;
        this.session = session;
    }

    synchronized void record(String tool, JsonObject args, String instance, String result, long durationMs, Long tick) {
        JsonObject line = Json.obj(
                "ts", Instant.now().toString(),
                "session", session,
                "instance", instance,
                "tick", tick,
                "tool", tool,
                "args", summarize(args),
                "result", result,
                "duration_ms", durationMs);
        try {
            Files.createDirectories(dir);
            Path file = dir.resolve("audit-" + LocalDate.now(ZoneOffset.UTC) + ".jsonl");
            Files.writeString(file, line + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            org.slf4j.LoggerFactory.getLogger(AuditLog.class).warn("Falha ao gravar auditoria: {}", e.toString());
        }
    }

    private static final int MAX_STRING = 300;
    private static final int MAX_ARRAY = 20;

    /** Parâmetros resumidos (RNF-06): strings longas viram tamanho + início, listas longas viram tamanho + amostra. */
    static com.google.gson.JsonElement summarize(com.google.gson.JsonElement e) {
        if (e == null || e.isJsonNull()) return e;
        if (e.isJsonObject()) {
            JsonObject o = new JsonObject();
            e.getAsJsonObject().entrySet().forEach(en -> o.add(en.getKey(), summarize(en.getValue())));
            return o;
        }
        if (e.isJsonArray()) {
            var a = e.getAsJsonArray();
            if (a.size() <= MAX_ARRAY) {
                var out = new com.google.gson.JsonArray();
                a.forEach(x -> out.add(summarize(x)));
                return out;
            }
            var out = new com.google.gson.JsonArray();
            for (int i = 0; i < 3; i++) out.add(summarize(a.get(i)));
            out.add("… +" + (a.size() - 3) + " itens");
            return out;
        }
        if (e.getAsJsonPrimitive().isString() && e.getAsString().length() > MAX_STRING) {
            String v = e.getAsString();
            return new com.google.gson.JsonPrimitive(v.substring(0, 120) + "… (" + v.length() + " caracteres)");
        }
        return e;
    }
}
