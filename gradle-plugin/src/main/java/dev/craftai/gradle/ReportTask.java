package dev.craftai.gradle;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.craftai.scenario.HtmlReport;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;

/**
 * Gera {@code build/craftai/gametest/report.html} a partir dos relatórios por cenário gravados pela ponte durante a
 * regressão (ADR-018). Roda como finalizador de {@code runCraftaiGameTest}, inclusive quando a regressão falha.
 */
public abstract class ReportTask extends DefaultTask {

    @Internal
    public abstract DirectoryProperty getScenarioReports();

    @Internal
    public abstract RegularFileProperty getHtml();

    /** Onde registrar a execução (run.json + cenários usados), para replay. Opcional. */
    @Internal
    public abstract DirectoryProperty getRunsDirectory();

    /** Cenários compilados que a execução usou (copiados para o registro). */
    @Internal
    public abstract DirectoryProperty getScenarioDirectory();

    @Internal
    public abstract MapProperty<String, String> getParameters();

    @Internal
    public abstract MapProperty<String, String> getJvmProps();

    @Internal
    public abstract MapProperty<String, String> getEnvironment();

    @TaskAction
    public void render() throws IOException {
        File dir = getScenarioReports().get().getAsFile();
        List<JsonObject> reports = new ArrayList<>();
        File[] files = dir.listFiles((d, n) -> n.endsWith(".json"));
        if (files != null) {
            java.util.Arrays.sort(files);
            for (File f : files) {
                try {
                    reports.add(JsonParser.parseString(Files.readString(f.toPath(), StandardCharsets.UTF_8)).getAsJsonObject());
                } catch (RuntimeException e) {
                    getLogger().warn("CraftAI: relatório ilegível ignorado: {}", f);
                }
            }
        }
        // Falhas consecutivas (vault: Diagnóstico e Pacote de Evidências) a partir das execuções registradas.
        if (getRunsDirectory().isPresent()) {
            Map<String, RunRecord.Streak> streaks = RunRecord.streaks(getRunsDirectory().get().getAsFile(), reports);
            for (JsonObject r : reports) {
                RunRecord.Streak st = r.has("id") ? streaks.get(r.get("id").getAsString()) : null;
                if (st == null || "passed".equals(str(r))) continue;
                r.addProperty("failStreak", st.runs());
                if (st.since() != null) r.addProperty("failingSince", st.since());
            }
            streaks.forEach((id, st) -> {
                if (st.runs() > 1) {
                    getLogger().warn("CraftAI: {} falha há {} execuções seguidas (desde {})", id, st.runs(), st.since());
                }
            });
        }
        // Falhas primeiro: é o que o leitor procura.
        reports.sort((a, b) -> Boolean.compare("passed".equals(str(a)), "passed".equals(str(b))));
        File html = getHtml().get().getAsFile();
        Files.createDirectories(html.getParentFile().toPath());
        Files.writeString(html.toPath(), HtmlReport.render("CraftAI — regressão", reports), StandardCharsets.UTF_8);
        long failed = reports.stream().filter(r -> !"passed".equals(str(r))).count();
        getLogger().lifecycle("CraftAI: relatório {} ({} execução(ões), {} falha(s))", html.toURI(), reports.size(), failed);
        Map<String, int[]> stability = HtmlReport.stability(reports);
        if (stability.values().stream().anyMatch(v -> v[0] > 1)) {
            stability.forEach((id, v) -> {
                if (v[1] > 0 && v[1] < v[0]) {
                    getLogger().warn("CraftAI: cenário INSTÁVEL {}: {} falha(s) em {} execuções ({}%)", id, v[1], v[0],
                            String.format(java.util.Locale.ROOT, "%.1f", 100.0 * v[1] / v[0]));
                }
            });
            long flaky = stability.values().stream().filter(v -> v[1] > 0 && v[1] < v[0]).count();
            getLogger().lifecycle("CraftAI: estabilidade — {} cenário(s), {} instável(is)", stability.size(), flaky);
        }
        if (getRunsDirectory().isPresent()) {
            File run = RunRecord.write(getRunsDirectory().get().getAsFile(),
                    getScenarioDirectory().isPresent() ? getScenarioDirectory().get().getAsFile() : null, html.getParentFile(),
                    getParameters().getOrElse(Map.of()), getJvmProps().getOrElse(Map.of()), getEnvironment().getOrElse(Map.of()), reports);
            getLogger().lifecycle("CraftAI: execução registrada em {} (reexecutar: ./gradlew craftaiTest -Pcraftai.replay={})",
                    run, run.getName());
        }
    }

    private static String str(JsonObject o) {
        return o.has("status") ? o.get("status").getAsString() : "";
    }
}
