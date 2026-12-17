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

    synchronized void record(String tool, JsonObject args, String instance, String result, long durationMs) {
        JsonObject line = Json.obj(
                "ts", Instant.now().toString(),
                "session", session,
                "instance", instance,
                "tool", tool,
                "args", args,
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
}
