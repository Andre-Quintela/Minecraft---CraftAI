package dev.craftai.gradle;

import dev.craftai.scenario.ApprovalManifest;
import dev.craftai.scenario.Problem;
import dev.craftai.scenario.ScenarioCompiler;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;

/**
 * {@code ./gradlew craftaiApprove --scenario <id>}: ação <b>humana</b> que aprova cenários (ADR-015). Grava o hash do
 * cenário e dos assets em {@code src/craftai/manifest.json}. Não existe equivalente no servidor MCP; recomenda-se negar
 * esta task nas permissões do agente e proteger o manifesto com CODEOWNERS.
 */
public abstract class ApproveScenariosTask extends DefaultTask {

    @Internal
    public abstract ConfigurableFileCollection getSources();

    @Internal
    public abstract DirectoryProperty getProjectDirectory();

    @Input
    @Option(option = "scenario", description = "Id do cenário a aprovar (o 'id' do arquivo). Pode repetir.")
    public abstract ListProperty<String> getScenarios();

    @Input
    @Option(option = "revoke", description = "Remove a aprovação dos cenários indicados em vez de aprovar.")
    public abstract Property<Boolean> getRevoke();

    @Input
    @Option(option = "list", description = "Só lista os cenários e o estado de aprovação, sem alterar nada.")
    public abstract Property<Boolean> getListOnly();

    @TaskAction
    public void approve() throws IOException {
        Path projectDir = getProjectDirectory().get().getAsFile().toPath();
        Path manifestFile = projectDir.resolve(ApprovalManifest.FILE);
        ApprovalManifest manifest = ApprovalManifest.load(manifestFile);

        // id → (source, texto, cenário compilado)
        Map<String, Object[]> byId = new LinkedHashMap<>();
        List<String> invalid = new ArrayList<>();
        for (File file : getSources().getFiles().stream().sorted().toList()) {
            String source = projectDir.relativize(file.toPath()).toString().replace('\\', '/');
            String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            ScenarioCompiler.Result r = ScenarioCompiler.compile(text, source);
            if (!r.problems().isEmpty() || r.scenarios().isEmpty()) {
                invalid.add(source + (r.problems().isEmpty() ? "" : ": " + r.problems().get(0)));
                continue;
            }
            byId.put(ApprovalManifest.baseId(r.scenarios().get(0)), new Object[] {source, text, r.scenarios().get(0)});
        }

        if (getListOnly().getOrElse(false) || getScenarios().get().isEmpty()) {
            StringBuilder sb = new StringBuilder("Cenários (" + ApprovalManifest.FILE + "):\n");
            for (var e : byId.entrySet()) {
                Object[] v = e.getValue();
                var check = manifest.check(e.getKey(), ApprovalManifest.hashScenario((String) v[1]),
                        ApprovalManifest.assetHashes((com.google.gson.JsonObject) v[2], projectDir));
                sb.append(String.format("  %-11s %s  (%s)%n", check.status().label(), e.getKey(), v[0]));
            }
            invalid.forEach(i -> sb.append("  inválido    ").append(i).append('\n'));
            getLogger().lifecycle(sb.toString().stripTrailing());
            if (getScenarios().get().isEmpty() && !getListOnly().getOrElse(false)) {
                getLogger().lifecycle("Use --scenario <id> para aprovar (ou --revoke para remover a aprovação).");
            }
            return;
        }

        boolean revoke = getRevoke().getOrElse(false);
        String by = System.getProperty("user.name", "desconhecido");
        for (String id : getScenarios().get()) {
            if (revoke) {
                if (!manifest.revoke(id)) throw new GradleException("Cenário não aprovado: " + id);
                getLogger().lifecycle("CraftAI: aprovação removida: {}", id);
                continue;
            }
            Object[] v = byId.get(id);
            if (v == null) {
                throw new GradleException("Cenário inexistente ou inválido: " + id + ". Ids válidos: " + byId.keySet()
                        + (invalid.isEmpty() ? "" : "\nInválidos: " + invalid));
            }
            manifest.approve(id, (String) v[0], ApprovalManifest.hashScenario((String) v[1]),
                    ApprovalManifest.assetHashes((com.google.gson.JsonObject) v[2], projectDir), by);
            getLogger().lifecycle("CraftAI: aprovado: {} ({})", id, v[0]);
        }
        manifest.save(manifestFile);
        getLogger().lifecycle("CraftAI: manifesto atualizado: {}. Faça commit dele junto com os cenários.", manifestFile);
    }
}
