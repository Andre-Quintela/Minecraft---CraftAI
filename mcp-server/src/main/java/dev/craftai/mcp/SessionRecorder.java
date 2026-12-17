package dev.craftai.mcp;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.craftai.protocol.Json;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Gravação de sessão exploratória (EP-12, HS-12.1): cada chamada de ferramenta, inclusive as de dentro de
 * {@code batch_execute}, vira uma linha de {@code run/craftai/sessions/<id>/trace.jsonl} com argumentos completos e
 * resultado. Vive no servidor MCP, então sobrevive a reinícios da instância.
 */
final class SessionRecorder {

    /** Ferramentas que não entram no trace (meta, leitura de logs, cenários). */
    private static final Set<String> SKIP = Set.of("recording_start", "recording_stop", "recording_status", "recording_to_draft",
            "batch_execute", "instance_status", "instance_logs", "scenario_validate", "scenario_run", "scenario_list");
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final Path root;
    private Path dir;
    private String id;
    private int calls;
    private Instant startedAt;

    SessionRecorder(Path sessionsDir) {
        this.root = sessionsDir;
    }

    synchronized boolean active() {
        return id != null;
    }

    synchronized JsonObject start(String name) {
        if (id != null) {
            throw new ToolException(dev.craftai.protocol.ErrorCode.INVALID_ARGUMENT, "Já existe uma gravação ativa: " + id,
                    "Use recording_stop antes de iniciar outra.");
        }
        String slug = name == null || name.isBlank() ? "sessao" : name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_.-]+", "_");
        id = LocalDateTime.now().format(TS) + "-" + slug;
        dir = root.resolve(id);
        calls = 0;
        startedAt = Instant.now();
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("trace.jsonl"), "", StandardCharsets.UTF_8);
        } catch (IOException e) {
            id = null;
            throw new ToolException(dev.craftai.protocol.ErrorCode.INTERNAL_ERROR, "Não foi possível criar " + dir + ": " + e.getMessage(), null);
        }
        return Json.obj("recording", id, "trace", dir.resolve("trace.jsonl").toString(),
                "hint", "Explore normalmente (de preferência com o jogo congelado). Depois: recording_stop e recording_to_draft.");
    }

    synchronized JsonObject stop() {
        if (id == null) throw new ToolException(dev.craftai.protocol.ErrorCode.INVALID_ARGUMENT, "Nenhuma gravação ativa.", null);
        JsonObject out = Json.obj("recording", id, "calls", calls, "trace", dir.resolve("trace.jsonl").toString(),
                "seconds", java.time.Duration.between(startedAt, Instant.now()).toSeconds(),
                "nextStep", "recording_to_draft {recording: \"" + id + "\", id: \"<mod>:<feature>/<caso>\"} gera o rascunho de cenário.");
        id = null;
        dir = null;
        return out;
    }

    synchronized JsonObject status() {
        return id == null ? Json.obj("recording", null) : Json.obj("recording", id, "calls", calls);
    }

    /** Registra uma chamada. {@code result} pode ser null (erro). */
    synchronized void record(String tool, JsonObject args, JsonObject result, String error) {
        if (id == null || SKIP.contains(tool)) return;
        JsonObject line = Json.obj("seq", ++calls, "ts", Instant.now().toString(), "tool", tool, "args", args);
        if (result != null) line.add("result", result);
        if (error != null) line.addProperty("error", error);
        try {
            Files.writeString(dir.resolve("trace.jsonl"), line + "\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        } catch (IOException e) {
            org.slf4j.LoggerFactory.getLogger(SessionRecorder.class).warn("Falha ao gravar trace: {}", e.toString());
        }
    }

    /** Lê o trace de uma gravação (a atual ou uma encerrada). */
    List<JsonObject> load(String recordingId) {
        Path file = root.resolve(recordingId).normalize().resolve("trace.jsonl");
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new ToolException(dev.craftai.protocol.ErrorCode.INVALID_ARGUMENT, "Gravação inexistente: " + recordingId,
                    "Gravações em " + root + ": " + list());
        }
        try {
            List<JsonObject> out = new ArrayList<>();
            for (String l : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (l.isBlank()) continue;
                JsonElement e = JsonParser.parseString(l);
                if (e.isJsonObject()) out.add(e.getAsJsonObject());
            }
            return out;
        } catch (IOException e) {
            throw new ToolException(dev.craftai.protocol.ErrorCode.INTERNAL_ERROR, "Falha ao ler " + file + ": " + e.getMessage(), null);
        }
    }

    synchronized String lastId() {
        if (id != null) return id;
        List<String> all = list();
        return all.isEmpty() ? null : all.get(all.size() - 1);
    }

    List<String> list() {
        if (!Files.isDirectory(root)) return List.of();
        try (var s = Files.list(root)) {
            return s.filter(Files::isDirectory).map(p -> p.getFileName().toString()).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }
}
