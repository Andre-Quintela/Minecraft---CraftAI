package dev.craftai.gradle;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.craftai.scenario.ApprovalManifest;
import dev.craftai.scenario.Problem;
import dev.craftai.scenario.ScenarioCompiler;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

/**
 * Compila os cenários YAML ({@code src/craftai/scenarios/**}, exceto {@code _drafts/}) para JSON validado, lido pela
 * ponte para registrar as test instances GameTest (ADR-012, ADR-024). Um cenário inválido falha o build com arquivo,
 * linha e caminho do problema.
 *
 * <p>Em modo regressão ({@link #getRegression()}), aplica o manifesto de aprovados (ADR-015): só entram cenários
 * aprovados, e um aprovado alterado depois da aprovação falha o build como <b>teste modificado</b>.
 */
public abstract class CompileScenariosTask extends DefaultTask {

    @Internal
    public abstract DirectoryProperty getSourceDirectory();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    /** Os YAML de {@link #getSourceDirectory()} (sem {@code _drafts/}); configurado pelo plugin. */
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract ConfigurableFileCollection getSources();

    /** Structure templates e o manifesto: mudanças neles invalidam a compilação. */
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract ConfigurableFileCollection getApprovalInputs();

    /** Raiz do projeto do mod, para o campo {@code source} dos relatórios e a busca de assets. */
    @Internal
    public abstract DirectoryProperty getProjectDirectory();

    /** true: só aprovados (e falha em "teste modificado"). */
    @Input
    public abstract Property<Boolean> getRegression();

    /** Em regressão, incluir também os não aprovados (os aprovados continuam conferidos). */
    @Input
    public abstract Property<Boolean> getIncludeUnapproved();

    /**
     * Filtro por tags em regressão ({@code -Pcraftai.tags=gui,!lento}): sem nomes positivos, entram todos; com eles, só
     * cenários com ao menos uma dessas tags. {@code !tag} exclui. Vazio = sem filtro.
     */
    @Input
    public abstract org.gradle.api.provider.ListProperty<String> getTags();

    /** true se as tags do cenário passam no filtro (inclusões: qualquer uma; exclusões: nenhuma). */
    static boolean tagsMatch(JsonObject scenario, List<String> filter) {
        if (filter == null || filter.isEmpty()) return true;
        Set<String> tags = new HashSet<>();
        if (scenario.has("tags") && scenario.get("tags").isJsonArray()) scenario.getAsJsonArray("tags").forEach(t -> tags.add(t.getAsString()));
        boolean anyInclude = false;
        boolean included = false;
        for (String f : filter) {
            if (f.startsWith("!")) {
                if (tags.contains(f.substring(1))) return false;
            } else {
                anyInclude = true;
                included |= tags.contains(f);
            }
        }
        return !anyInclude || included;
    }

    @TaskAction
    public void compile() throws IOException {
        Path out = getOutputDirectory().get().getAsFile().toPath();
        deleteContents(out);
        boolean regression = getRegression().getOrElse(false);
        boolean includeUnapproved = getIncludeUnapproved().getOrElse(false);
        Path projectDir = getProjectDirectory().get().getAsFile().toPath();
        Path sourceDir = getSourceDirectory().get().getAsFile().toPath();
        ApprovalManifest manifest = ApprovalManifest.load(projectDir.resolve(ApprovalManifest.FILE));

        List<String> errors = new ArrayList<>();
        List<String> modified = new ArrayList<>();
        Map<String, String> ids = new HashMap<>();
        Set<String> seenBaseIds = new HashSet<>();
        int count = 0;
        int skipped = 0;
        int filtered = 0;
        for (File file : getSources().getFiles().stream().sorted().toList()) {
            String source = projectDir.relativize(file.toPath()).toString().replace('\\', '/');
            try {
                String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                ScenarioCompiler.Result r = ScenarioCompiler.compile(text, source);
                for (Problem p : r.problems()) errors.add(source + ": " + p);
                if (!r.problems().isEmpty() || r.scenarios().isEmpty()) continue;

                String baseId = ApprovalManifest.baseId(r.scenarios().get(0));
                seenBaseIds.add(baseId);
                ApprovalManifest.Check check = manifest.check(baseId, ApprovalManifest.hashScenario(text),
                        ApprovalManifest.assetHashes(r.scenarios().get(0), projectDir));
                if (check.status() == ApprovalManifest.Status.MODIFIED) {
                    modified.add(baseId + " (" + source + "): " + check.detail());
                }
                if (regression && check.status() == ApprovalManifest.Status.UNAPPROVED && !includeUnapproved) {
                    skipped++;
                    continue;
                }
                if (regression && !tagsMatch(r.scenarios().get(0), getTags().getOrElse(List.of()))) {
                    filtered++;
                    continue;
                }

                JsonArray arr = new JsonArray();
                for (JsonObject sc : r.scenarios()) {
                    String id = sc.get("id").getAsString();
                    String previous = ids.putIfAbsent(id, source);
                    if (previous != null) errors.add(source + ": id duplicado '" + id + "' (já usado em " + previous + ")");
                    sc.addProperty("approval", check.status().label());
                    arr.add(sc);
                    count++;
                }
                String rel = sourceDir.relativize(file.toPath()).toString().replace('\\', '/').replaceAll("\\.ya?ml$", ".json");
                Path target = out.resolve(rel);
                Files.createDirectories(target.getParent());
                Files.writeString(target, new GsonBuilder().setPrettyPrinting().create().toJson(arr), StandardCharsets.UTF_8);
            } catch (IOException e) {
                errors.add(source + ": " + e.getMessage());
            }
        }
        for (var e : manifest.entries().entrySet()) {
            if (!seenBaseIds.contains(e.getKey())) {
                modified.add(e.getKey() + " (" + e.getValue().source() + "): cenário aprovado removido ou com id alterado");
            }
        }

        if (!errors.isEmpty()) {
            throw new GradleException("Cenário(s) inválido(s):\n  " + String.join("\n  ", errors));
        }
        if (!modified.isEmpty()) {
            String msg = "Teste modificado: cenário(s) aprovado(s) diverge(m) do manifesto " + ApprovalManifest.FILE + ":\n  "
                    + String.join("\n  ", modified)
                    + "\nRevise a mudança. Se ela for intencional, um humano reaprova com ./gradlew craftaiApprove --scenario <id> (ADR-015).";
            if (regression) throw new GradleException(msg);
            getLogger().warn("CraftAI: " + msg);
        }
        getLogger().lifecycle("CraftAI: {} cenário(s) compilado(s) em {}{}", count, out,
                regression ? " (regressão: " + skipped + " arquivo(s) não aprovado(s) ignorado(s)"
                        + (filtered > 0 ? ", " + filtered + " fora do filtro de tags " + getTags().get() : "") + ")" : "");
        if (regression && count == 0 && filtered > 0) {
            getLogger().warn("CraftAI: nenhum cenário com as tags {}.", getTags().get());
        } else if (regression && count == 0) {
            getLogger().warn("CraftAI: nenhum cenário aprovado. Aprove com ./gradlew craftaiApprove --scenario <id> "
                    + "ou rode com -Pcraftai.includeUnapproved=true.");
        }
    }

    static void deleteContents(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) return;
        try (var walk = Files.walk(dir)) {
            for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
                if (!p.equals(dir)) Files.delete(p);
            }
        }
    }
}
