package dev.craftai.gradle;

import net.neoforged.moddevgradle.dsl.ModDevExtension;
import net.neoforged.moddevgradle.dsl.RunModel;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;

/**
 * Plugin {@code dev.craftai}.
 *
 * <p>Cria as runs {@code craftaiClient} e {@code craftaiServer} (tasks {@code runCraftaiClient}/{@code runCraftaiServer}),
 * com diretório de jogo isolado em {@code run/craftai/} (ADR-019) e as propriedades de conexão com o servidor MCP
 * recebidas como propriedades Gradle ({@code -Pcraftai.url=... -Pcraftai.token=...}).
 *
 * <p>A ponte só é adicionada a essas runs: ela nunca entra na configuração de publicação do mod (ameaça T2).
 */
public class CraftAIPlugin implements Plugin<Project> {

    static final String EXTRA_PROPERTIES = "craftai.jvmProps";
    static final String[] FORWARDED_PROPERTIES = {"craftai.url", "craftai.token", "craftai.instance"};

    @Override
    public void apply(Project project) {
        project.getPluginManager().withPlugin("net.neoforged.moddev", plugin -> configure(project));
    }

    private void configure(Project project) {
        ModDevExtension neoForge = (ModDevExtension) project.getExtensions().getByName("neoForge");

        // No monorepo do CraftAI a ponte é um projeto irmão; fora dele (futuro) virá de um repositório Maven.
        Project bridge = project.getRootProject().findProject(":bridge");
        if (bridge != null && bridge != project) {
            project.evaluationDependsOn(bridge.getPath());
            SourceSet bridgeMain = bridge.getExtensions().getByType(SourceSetContainer.class).getByName("main");
            neoForge.getMods().maybeCreate("craftai_bridge").sourceSet(bridgeMain);
        }

        neoForge.getRuns().create("craftaiClient", run -> {
            run.client();
            configureRun(project, run, "client");
        });
        neoForge.getRuns().create("craftaiServer", run -> {
            run.server();
            run.programArgument("--nogui");
            configureRun(project, run, "server");
        });

        if (bridge != null && bridge != project) {
            // Classes da ponte disponíveis só no classpath das runs (localRuntime não é publicado).
            project.getConfigurations().maybeCreate("localRuntime");
            project.getConfigurations().getByName("runtimeClasspath")
                    .extendsFrom(project.getConfigurations().getByName("localRuntime"));
            project.getDependencies().add("localRuntime", bridge);
        }
    }

    private void configureRun(Project project, RunModel run, String side) {
        run.getGameDirectory().set(project.getLayout().getProjectDirectory().dir("run/craftai/" + side));
        run.disableIdeRun();
        for (String key : FORWARDED_PROPERTIES) {
            Provider<String> value = project.getProviders().gradleProperty(key).orElse("");
            run.getSystemProperties().put(key, value);
        }
        run.getSystemProperties().put("craftai.side", side);
        // Propriedades extras pedidas pelo agente (ex.: flags de config/bugs do mod), em Base64 URL-safe de linhas k=v.
        String extra = project.getProviders().gradleProperty(EXTRA_PROPERTIES).getOrNull();
        if (extra != null && !extra.isBlank()) {
            String decoded = new String(java.util.Base64.getUrlDecoder().decode(extra.trim()), java.nio.charset.StandardCharsets.UTF_8);
            for (String line : decoded.split("\n")) {
                int eq = line.indexOf('=');
                if (eq > 0) run.getSystemProperties().put(line.substring(0, eq), line.substring(eq + 1));
            }
        }
        // A saída do jogo é lida pelo servidor MCP como UTF-8 (no Windows o padrão seria o code page local).
        run.jvmArgument("-Dstdout.encoding=UTF-8");
        run.jvmArgument("-Dstderr.encoding=UTF-8");
    }
}
