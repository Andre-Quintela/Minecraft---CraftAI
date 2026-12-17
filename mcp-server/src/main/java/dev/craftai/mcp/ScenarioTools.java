package dev.craftai.mcp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.Methods;
import dev.craftai.scenario.ApprovalManifest;
import dev.craftai.scenario.Problem;
import dev.craftai.scenario.ScenarioCompiler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Cenários (F2): validação, execução ao vivo e relatórios (vault: EP-10, Relatórios). */
final class ScenarioTools {
    static final String SCENARIO_DIR = "src/craftai/scenarios";
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final InstanceManager instances;
    private final McpConfig config;

    ScenarioTools(InstanceManager instances, McpConfig config) {
        this.instances = instances;
        this.config = config;
    }

    Path scenarioDir() {
        return config.moduleDir().resolve(SCENARIO_DIR);
    }

    // ------------------------------------------------------------------ fonte do cenário

    private record Source(String text, String name, Path path) {}

    /** {@code path} (relativo ao módulo, dentro do projeto) ou {@code content} (YAML inline, para rascunhos). */
    private Source source(JsonObject args) {
        String content = Json.str(args, "content", null);
        String path = Json.str(args, "path", null);
        if (content != null && path != null) throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Use 'path' OU 'content'.", null);
        if (content != null) return new Source(content, "<inline>", null);
        if (path == null) throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Informe 'path' (arquivo .yaml) ou 'content' (YAML).", null);
        Path p = resolveInProject(path);
        try {
            return new Source(Files.readString(p, StandardCharsets.UTF_8), config.moduleDir().relativize(p).toString().replace('\\', '/'), p);
        } catch (IOException e) {
            throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Não foi possível ler " + p + ": " + e.getMessage(),
                    "Use scenario_list para ver os cenários disponíveis.");
        }
    }

    /** Resolve relativo ao módulo; recusa caminhos fora do projeto. */
    Path resolveInProject(String path) {
        Path base = config.moduleDir();
        Path p = base.resolve(path).toAbsolutePath().normalize();
        if (!Files.exists(p)) {
            Path alt = scenarioDir().resolve(path).toAbsolutePath().normalize();
            if (Files.exists(alt)) p = alt;
        }
        if (!p.startsWith(config.projectDir())) {
            throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Caminho fora do projeto: " + path, null);
        }
        return p;
    }

    private ScenarioCompiler.Result compile(Source src) {
        return ScenarioCompiler.compile(src.text, src.name);
    }

    /**
     * Estado de aprovação (ADR-015) lido do manifesto do módulo. O MCP só lê: aprovar é ação humana via Gradle.
     * Retorna null para cenários inline (sem arquivo).
     */
    private JsonObject approval(Source src, ScenarioCompiler.Result r) {
        if (src.path == null || !r.ok() || r.scenarios().isEmpty()) return null;
        try {
            ApprovalManifest m = ApprovalManifest.load(config.moduleDir().resolve(ApprovalManifest.FILE));
            JsonObject first = r.scenarios().get(0);
            ApprovalManifest.Check c = m.check(ApprovalManifest.baseId(first), ApprovalManifest.hashScenario(src.text),
                    ApprovalManifest.assetHashes(first, config.moduleDir()));
            JsonObject o = Json.obj("status", c.status().label(), "detail", c.detail());
            if (c.status() == ApprovalManifest.Status.MODIFIED) {
                o.addProperty("warning", "Cenário APROVADO alterado depois da aprovação: a regressão vai falhar como 'teste modificado'. "
                        + "Não altere testes aprovados para fazê-los passar; corrija o código do mod ou peça revisão humana (ADR-015).");
            } else if (c.status() == ApprovalManifest.Status.APPROVED) {
                o.addProperty("note", "Cenário aprovado: não o edite. Mudanças exigem reaprovação humana.");
            }
            return o;
        } catch (IOException | RuntimeException e) {
            return Json.obj("status", "unknown", "detail", "Manifesto ilegível: " + e.getMessage());
        }
    }

    private static JsonArray problems(List<Problem> list) {
        JsonArray a = new JsonArray();
        for (Problem p : list) a.add(p.toString());
        return a;
    }

    // ------------------------------------------------------------------ ferramentas

    JsonObject validate(JsonObject args) {
        Source src = source(args);
        ScenarioCompiler.Result r = compile(src);
        if (!r.ok()) {
            return Json.obj("valid", false, "source", src.name, "problems", problems(r.problems()),
                    "hint", "Corrija os problemas (linha e caminho indicados) e valide de novo.");
        }
        JsonArray ids = new JsonArray();
        int steps = 0;
        for (JsonObject s : r.scenarios()) {
            ids.add(s.get("id").getAsString());
            steps += s.getAsJsonArray("setup").size() + s.getAsJsonArray("steps").size();
        }
        JsonObject out = Json.obj("valid", true, "source", src.name, "instances", ids, "totalSteps", steps);
        JsonObject appr = approval(src, r);
        if (appr != null) out.add("approval", appr);
        return out;
    }

    JsonObject run(JsonObject args) {
        Source src = source(args);
        ScenarioCompiler.Result r = compile(src);
        if (!r.ok()) {
            throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Cenário inválido (" + r.problems().size() + " problema(s)).",
                    "Corrija e rode de novo. Use scenario_validate para iterar.", String.join("\n", r.problems().stream().map(Problem::toString).toList()));
        }
        List<JsonObject> reports = new ArrayList<>();
        for (JsonObject sc : r.scenarios()) {
            JsonObject p = Json.obj("scenario", sc);
            if (args.has("origin")) p.add("origin", args.get("origin"));
            int timeout = sc.get("timeout_ticks").getAsInt();
            JsonObject rep = instances.call(Methods.SCENARIO_RUN, p, Duration.ofSeconds(60 + timeout / 20)).getAsJsonObject();
            if (!"passed".equals(Json.str(rep, "status", "")) && Json.bool(args, "screenshotOnFailure", true)) attachScreenshot(rep, sc);
            reports.add(rep);
        }
        JsonObject out = summarize(src.name, reports, Json.bool(args, "verbose", false));
        JsonObject appr = approval(src, r);
        if (appr != null) out.add("approval", appr);
        return out;
    }

    JsonObject list(JsonObject args) {
        JsonArray files = new JsonArray();
        Path dir = scenarioDir();
        if (Files.isDirectory(dir)) {
            try (Stream<Path> walk = Files.walk(dir)) {
                for (Path f : walk.filter(x -> x.toString().endsWith(".yaml") || x.toString().endsWith(".yml")).sorted().toList()) {
                    String rel = config.moduleDir().relativize(f).toString().replace('\\', '/');
                    JsonObject o = Json.obj("path", rel, "draft", rel.contains("/_drafts/"));
                    try {
                        String text = Files.readString(f, StandardCharsets.UTF_8);
                        ScenarioCompiler.Result res = ScenarioCompiler.compile(text, rel);
                        JsonObject appr = approval(new Source(text, rel, f), res);
                        if (appr != null) o.addProperty("approval", Json.str(appr, "status", "?"));
                        if (res.ok()) {
                            JsonArray ids = new JsonArray();
                            res.scenarios().forEach(s -> ids.add(s.get("id").getAsString()));
                            o.add("instances", ids);
                            if (res.scenarios().get(0).has("title")) o.add("title", res.scenarios().get(0).get("title"));
                        } else {
                            o.addProperty("problems", res.problems().size());
                        }
                    } catch (IOException e) {
                        o.addProperty("error", e.getMessage());
                    }
                    files.add(o);
                }
            } catch (IOException e) {
                throw new ToolException(ErrorCode.INTERNAL_ERROR, "Falha ao listar " + dir + ": " + e.getMessage(), null);
            }
        }
        return Json.obj("directory", config.moduleDir().relativize(dir).toString().replace('\\', '/'), "files", files,
                "hint", files.isEmpty() ? "Nenhum cenário ainda. Crie arquivos .yaml em " + SCENARIO_DIR + " (rascunhos em _drafts/)." : null);
    }

    /**
     * Evidência visual da falha (vault: Diagnóstico e Pacote de Evidências): numa instância client, fotografa a arena
     * de cima e de frente logo após o fim do cenário. Em server, não há o que fazer.
     */
    private void attachScreenshot(JsonObject rep, JsonObject sc) {
        Instance inst = instances.current();
        if (inst == null || inst.type != Instance.Type.CLIENT || !rep.has("origin")) return;
        int[] o = Json.pos(rep, "origin");
        int[] size = {5, 4, 5};
        JsonObject arena = sc.has("arena") ? sc.getAsJsonObject("arena") : new JsonObject();
        if (arena.has("size")) for (int i = 0; i < 3; i++) size[i] = arena.getAsJsonArray("size").get(i).getAsInt();
        int cx = o[0] + size[0] / 2;
        int cz = o[2] + size[2] / 2;
        int dist = Math.max(size[0], size[2]) + 2;
        JsonObject p = Json.obj("from", Json.pos(cx, o[1] + size[1] + dist / 2 + 1, o[2] - dist), "lookAt", Json.pos(cx, o[1] + 1, cz),
                "maxWidth", 960);
        JsonObject ev = rep.has("evidence") && rep.get("evidence").isJsonObject() ? rep.getAsJsonObject("evidence") : new JsonObject();
        try {
            JsonObject shot = instances.call(Methods.CLIENT_SCREENSHOT, p, Duration.ofSeconds(30)).getAsJsonObject();
            ev.addProperty("screenshot", Json.str(shot, "path", null));
        } catch (RuntimeException e) {
            ev.addProperty("screenshotError", e.getMessage());
        }
        rep.add("evidence", ev);
    }

    // ------------------------------------------------------------------ relatórios

    private JsonObject summarize(String source, List<JsonObject> reports, boolean verbose) {
        int passed = 0;
        JsonArray results = new JsonArray();
        for (JsonObject rep : reports) {
            boolean ok = "passed".equals(Json.str(rep, "status", ""));
            if (ok) passed++;
            JsonObject compact = Json.obj("id", Json.str(rep, "id", "?"), "status", Json.str(rep, "status", "?"),
                    "ticks", rep.get("ticks"), "message", Json.str(rep, "message", null));
            if (!ok && rep.has("failedStep")) compact.add("failedStep", rep.get("failedStep"));
            if (!ok && rep.has("diagnosis")) compact.add("diagnosis", rep.get("diagnosis"));
            if (verbose) compact.add("steps", rep.get("steps"));
            results.add(compact);
        }
        Path reportDir = writeReports(source, reports);
        JsonObject out = Json.obj("source", source, "total", reports.size(), "passed", passed, "failed", reports.size() - passed,
                "results", results);
        if (reportDir != null) {
            out.addProperty("reportDir", reportDir.toString());
            if (passed < reports.size()) {
                out.addProperty("evidence", "Passos completos e evidências (logs, blocos, entidades e o que o mod mudou desde a última ação) em "
                        + reportDir.resolve("report.html") + " e report.json.");
            }
        }
        return out;
    }

    private Path writeReports(String source, List<JsonObject> reports) {
        try {
            Path dir = config.craftaiDir().resolve("reports").resolve(LocalDateTime.now().format(TS) + "-"
                    + source.replaceAll("[^A-Za-z0-9_.-]+", "_"));
            Files.createDirectories(dir);
            // Screenshots de evidência vão junto do relatório (o HTML as referencia pelo nome).
            for (JsonObject r : reports) {
                if (!r.has("evidence") || !r.get("evidence").isJsonObject()) continue;
                JsonObject ev = r.getAsJsonObject("evidence");
                String shot = Json.str(ev, "screenshot", null);
                if (shot == null || !Files.isRegularFile(Path.of(shot))) continue;
                String name = Json.str(r, "id", "cenario").replaceAll("[^A-Za-z0-9_.-]+", "_") + ".png";
                Files.copy(Path.of(shot), dir.resolve(name), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                ev.addProperty("screenshot", name);
            }
            JsonArray all = new JsonArray();
            reports.forEach(all::add);
            Files.writeString(dir.resolve("report.json"), new com.google.gson.GsonBuilder().setPrettyPrinting()
                    .disableHtmlEscaping().create().toJson(all), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("junit.xml"), JUnitXml.write("craftai:" + source, reports), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("report.html"), dev.craftai.scenario.HtmlReport.render("CraftAI — " + source, reports),
                    StandardCharsets.UTF_8);
            return dir;
        } catch (IOException e) {
            return null;
        }
    }
}
