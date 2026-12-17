package dev.craftai.mcp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.craftai.protocol.Json;
import dev.craftai.scenario.ApprovalManifest;
import dev.craftai.scenario.ScenarioCompiler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Cobertura das specs de feature por cenários (EP-13, HS-13.3; ADR-016). Lê as regras {@code **R1 — título**} de
 * {@code docs/features/*.md} e cruza com {@code spec}/{@code covers} dos cenários, separando aprovados, não aprovados e
 * rascunhos.
 */
final class SpecCoverage {

    /** "- **R1 — Processamento:** ..." (aceita —, – ou -). */
    static final Pattern RULE = Pattern.compile("^\\s*[-*]\\s*\\*\\*(R\\d+)\\s*[—–-]\\s*([^*:]+?):?\\*\\*");

    private final McpConfig config;

    SpecCoverage(McpConfig config) {
        this.config = config;
    }

    private record Rule(String id, String title) {}

    private record ScenarioInfo(String id, String spec, List<String> covers, String approval, boolean draft) {}

    JsonObject compute() {
        Map<String, Path> specs = findSpecs();
        List<ScenarioInfo> scenarios = loadScenarios();
        JsonArray out = new JsonArray();
        int totalRules = 0;
        int coveredApproved = 0;
        int coveredAny = 0;
        for (var e : specs.entrySet()) {
            List<Rule> rules = parseRules(e.getValue());
            JsonArray ruleArr = new JsonArray();
            JsonArray uncovered = new JsonArray();
            for (Rule r : rules) {
                totalRules++;
                JsonArray approved = new JsonArray();
                JsonArray pending = new JsonArray();
                JsonArray drafts = new JsonArray();
                for (ScenarioInfo s : scenarios) {
                    if (!sameSpec(s.spec, e.getKey()) || !s.covers.contains(r.id)) continue;
                    if (s.draft) drafts.add(s.id);
                    else if (s.approval.equals("approved")) approved.add(s.id);
                    else pending.add(s.id + (s.approval.equals("modified") ? " (modificado)" : ""));
                }
                if (!approved.isEmpty()) coveredApproved++;
                if (!approved.isEmpty() || !pending.isEmpty()) coveredAny++;
                else uncovered.add(r.id + " — " + r.title);
                JsonObject ro = Json.obj("rule", r.id, "title", r.title);
                if (!approved.isEmpty()) ro.add("approved", approved);
                if (!pending.isEmpty()) ro.add("unapproved", pending);
                if (!drafts.isEmpty()) ro.add("drafts", drafts);
                ruleArr.add(ro);
            }
            out.add(Json.obj("spec", e.getKey(), "rules", ruleArr, "uncovered", uncovered));
        }
        JsonArray orphans = new JsonArray();
        for (ScenarioInfo s : scenarios) {
            if (s.spec == null || specs.keySet().stream().noneMatch(k -> sameSpec(s.spec, k))) orphans.add(s.id);
        }
        return Json.obj("specs", out,
                "summary", Json.obj("rules", totalRules, "coveredByApproved", coveredApproved, "coveredByAnyScenario", coveredAny),
                "scenariosWithoutSpec", orphans.isEmpty() ? null : orphans,
                "hint", specs.isEmpty() ? "Nenhuma spec em docs/features/. Escreva uma com regras '- **R1 — Título:** ...'." : null);
    }

    private static boolean sameSpec(String scenarioSpec, String specKey) {
        if (scenarioSpec == null) return false;
        String a = scenarioSpec.replace('\\', '/').replaceFirst("^\\./", "");
        return a.equals(specKey) || specKey.endsWith("/" + a) || a.endsWith("/" + specKey);
    }

    /** docs/features/*.md do módulo e da raiz do projeto (exceto _*.md, como modelos), por caminho relativo à raiz. */
    private Map<String, Path> findSpecs() {
        Map<String, Path> out = new LinkedHashMap<>();
        Set<Path> dirs = new LinkedHashSet<>(List.of(config.moduleDir().resolve("docs/features"), config.projectDir().resolve("docs/features")));
        for (Path dir : dirs) {
            if (!Files.isDirectory(dir)) continue;
            try (Stream<Path> s = Files.list(dir)) {
                for (Path f : s.filter(p -> p.toString().endsWith(".md") && !p.getFileName().toString().startsWith("_")).sorted().toList()) {
                    out.putIfAbsent(config.projectDir().relativize(f).toString().replace('\\', '/'), f);
                }
            } catch (IOException ignored) {
                // diretório ilegível: tratado como ausente
            }
        }
        return out;
    }

    static List<Rule> parseRules(Path spec) {
        List<Rule> rules = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(spec, StandardCharsets.UTF_8)) {
                Matcher m = RULE.matcher(line);
                if (m.find()) rules.add(new Rule(m.group(1), m.group(2).trim()));
            }
        } catch (IOException ignored) {
            // spec ilegível: sem regras
        }
        return rules;
    }

    private List<ScenarioInfo> loadScenarios() {
        List<ScenarioInfo> out = new ArrayList<>();
        Path dir = config.moduleDir().resolve(ScenarioTools.SCENARIO_DIR);
        if (!Files.isDirectory(dir)) return out;
        ApprovalManifest manifest;
        try {
            manifest = ApprovalManifest.load(config.moduleDir().resolve(ApprovalManifest.FILE));
        } catch (IOException | RuntimeException e) {
            manifest = new ApprovalManifest();
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path f : walk.filter(p -> p.toString().endsWith(".yaml") || p.toString().endsWith(".yml")).sorted().toList()) {
                String rel = config.moduleDir().relativize(f).toString().replace('\\', '/');
                String text = Files.readString(f, StandardCharsets.UTF_8);
                ScenarioCompiler.Result r = ScenarioCompiler.compile(text, rel);
                if (!r.ok() || r.scenarios().isEmpty()) continue;
                JsonObject first = r.scenarios().get(0);
                String baseId = ApprovalManifest.baseId(first);
                String approval = manifest.check(baseId, ApprovalManifest.hashScenario(text),
                        ApprovalManifest.assetHashes(first, config.moduleDir())).status().label();
                List<String> covers = new ArrayList<>();
                if (first.has("covers") && first.get("covers").isJsonArray()) {
                    for (JsonElement c : first.getAsJsonArray("covers")) covers.add(c.getAsString());
                }
                out.add(new ScenarioInfo(baseId, Json.str(first, "spec", null), covers, approval, rel.contains("/_drafts/")));
            }
        } catch (IOException ignored) {
            // leitura parcial
        }
        return out;
    }
}
