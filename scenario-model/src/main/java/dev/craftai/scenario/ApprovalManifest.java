package dev.craftai.scenario;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Manifesto de cenários aprovados (ADR-015): {@code src/craftai/manifest.json}, versionado no repositório do mod.
 *
 * <p>Guarda, por id de cenário (o {@code id} do arquivo, antes da expansão de {@code parameters}), o SHA-256 do YAML
 * (com quebras de linha normalizadas para LF, para o hash não depender de {@code core.autocrlf}) e dos assets
 * referenciados (structure templates da arena). Só o desenvolvedor atualiza o manifesto, pela task Gradle
 * {@code craftaiApprove}; o servidor MCP apenas lê.
 */
public final class ApprovalManifest {

    public static final String FILE = "src/craftai/manifest.json";
    public static final int VERSION = 1;
    /** Structure templates capturadas pelo CraftAI (arena_capture), fora do jar do mod. */
    public static final String STRUCTURES_DIR = "src/craftai/structures";

    /** Estado de aprovação de um cenário. */
    public enum Status {
        /** Aprovado e idêntico ao conteúdo aprovado. */
        APPROVED,
        /** Aprovado, mas o cenário ou um asset mudou depois da aprovação ("teste modificado"). */
        MODIFIED,
        /** Nunca aprovado (rascunho ou novo): não conta como regressão. */
        UNAPPROVED;

        public String label() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Uma entrada do manifesto. */
    public record Entry(String source, String sha256, Map<String, String> assets, String approvedAt, String approvedBy) {}

    /** Resultado da verificação de um cenário: estado e o que divergiu. */
    public record Check(Status status, String detail) {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final Map<String, Entry> approved = new TreeMap<>();

    public static ApprovalManifest load(Path file) throws IOException {
        ApprovalManifest m = new ApprovalManifest();
        if (!Files.isRegularFile(file)) return m;
        JsonElement root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
        if (!root.isJsonObject()) throw new IOException("Manifesto inválido (esperado objeto JSON): " + file);
        JsonObject o = root.getAsJsonObject();
        if (o.has("version") && o.get("version").getAsInt() != VERSION) {
            throw new IOException("Versão de manifesto não suportada: " + o.get("version") + " (esperado " + VERSION + ")");
        }
        JsonObject list = o.has("approved") ? o.getAsJsonObject("approved") : new JsonObject();
        for (var e : list.entrySet()) {
            JsonObject v = e.getValue().getAsJsonObject();
            Map<String, String> assets = new TreeMap<>();
            if (v.has("assets")) v.getAsJsonObject("assets").entrySet().forEach(a -> assets.put(a.getKey(), a.getValue().getAsString()));
            m.approved.put(e.getKey(), new Entry(str(v, "source"), str(v, "sha256"), assets, str(v, "approved_at"), str(v, "approved_by")));
        }
        return m;
    }

    public void save(Path file) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        root.addProperty("_comment", "Gerado por ./gradlew craftaiApprove. Não edite à mão; alterações exigem revisão humana (ADR-015).");
        JsonObject list = new JsonObject();
        for (var e : approved.entrySet()) {
            Entry v = e.getValue();
            JsonObject o = new JsonObject();
            o.addProperty("source", v.source());
            o.addProperty("sha256", v.sha256());
            if (!v.assets().isEmpty()) {
                JsonObject a = new JsonObject();
                v.assets().forEach(a::addProperty);
                o.add("assets", a);
            }
            o.addProperty("approved_at", v.approvedAt());
            o.addProperty("approved_by", v.approvedBy());
            list.add(e.getKey(), o);
        }
        root.add("approved", list);
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
    }

    public Map<String, Entry> entries() {
        return java.util.Collections.unmodifiableMap(approved);
    }

    public boolean contains(String id) {
        return approved.containsKey(id);
    }

    public void approve(String id, String source, String sha256, Map<String, String> assets, String by) {
        approved.put(id, new Entry(source, sha256, new TreeMap<>(assets), Instant.now().toString(), by));
    }

    public boolean revoke(String id) {
        return approved.remove(id) != null;
    }

    /** Compara o conteúdo atual com o aprovado. */
    public Check check(String id, String sha256, Map<String, String> assets) {
        Entry e = approved.get(id);
        if (e == null) return new Check(Status.UNAPPROVED, "não aprovado");
        if (!e.sha256().equals(sha256)) {
            return new Check(Status.MODIFIED, "cenário alterado depois da aprovação de " + e.approvedAt());
        }
        Map<String, String> want = new LinkedHashMap<>(e.assets());
        for (var a : want.entrySet()) {
            String now = assets.get(a.getKey());
            if (now == null) return new Check(Status.MODIFIED, "asset aprovado ausente: " + a.getKey());
            if (!now.equals(a.getValue())) return new Check(Status.MODIFIED, "asset alterado: " + a.getKey());
        }
        for (String k : assets.keySet()) {
            if (!want.containsKey(k)) return new Check(Status.MODIFIED, "asset novo não aprovado: " + k);
        }
        return new Check(Status.APPROVED, "aprovado em " + e.approvedAt());
    }

    // ------------------------------------------------------------------ hashes

    /** SHA-256 do texto do cenário com quebras de linha normalizadas (CRLF/CR → LF). */
    public static String hashScenario(String text) {
        return sha256(text.replace("\r\n", "\n").replace('\r', '\n').getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Assets referenciados por um cenário compilado: hoje, a structure template de {@code arena.structure}, procurada em
     * {@code src/craftai/structures/<ns>/<path>.nbt} (capturas do CraftAI) e depois em
     * {@code src/main/resources/data/<ns>/structure/<path>.nbt} do módulo. Ausente no disco = sem hash (o jogo acusa).
     */
    public static Map<String, String> assetHashes(JsonObject scenario, Path moduleDir) throws IOException {
        Map<String, String> out = new TreeMap<>();
        JsonObject arena = scenario.has("arena") && scenario.get("arena").isJsonObject() ? scenario.getAsJsonObject("arena") : null;
        if (arena != null && arena.has("structure")) {
            String id = arena.get("structure").getAsString();
            int colon = id.indexOf(':');
            String ns = colon < 0 ? "minecraft" : id.substring(0, colon);
            String path = colon < 0 ? id : id.substring(colon + 1);
            Path nbt = moduleDir.resolve(STRUCTURES_DIR + "/" + ns + "/" + path + ".nbt");
            if (!Files.isRegularFile(nbt)) nbt = moduleDir.resolve("src/main/resources/data/" + ns + "/structure/" + path + ".nbt");
            if (Files.isRegularFile(nbt)) out.put("structure:" + id, sha256(Files.readAllBytes(nbt)));
        }
        return out;
    }

    /** Id do arquivo (antes da expansão de parâmetros): {@code craftai_example:crusher/recipes/raw_iron} → base. */
    public static String baseId(JsonObject compiledScenario) {
        if (compiledScenario.has("base_id")) return compiledScenario.get("base_id").getAsString();
        return compiledScenario.get("id").getAsString();
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
    }
}
