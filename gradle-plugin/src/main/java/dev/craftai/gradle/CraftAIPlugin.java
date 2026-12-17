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
 * <p>Cria as runs {@code craftaiClient}, {@code craftaiServer} e {@code craftaiGameTest} (tasks {@code runCraftai*}) e a task
 * {@code craftaiCompileScenarios} (cenários YAML → JSON, ADR-024). Todas as runs têm
 * diretório de jogo isolado em {@code run/craftai/} (ADR-019) e as propriedades de conexão com o servidor MCP
 * recebidas como propriedades Gradle ({@code -Pcraftai.url=... -Pcraftai.token=...}).
 *
 * <p>A ponte só é adicionada a essas runs: ela nunca entra na configuração de publicação do mod (ameaça T2).
 */
public class CraftAIPlugin implements Plugin<Project> {

    static final String EXTRA_PROPERTIES = "craftai.jvmProps";
    static final String COMPILE_TASK = "craftaiCompileScenarios";
    static final String SCENARIO_SOURCE = "src/craftai/scenarios";
    static final String STRUCTURE_SOURCE = "src/craftai/structures";
    static final String SCENARIO_OUTPUT = "craftai/scenarios";
    static final String COMPILE_REGRESSION_TASK = "craftaiCompileRegression";
    static final String REGRESSION_OUTPUT = "craftai/regression";
    static final String GAMETEST_REPORT = "craftai/gametest/junit.xml";
    static final String[] FORWARDED_PROPERTIES = {"craftai.url", "craftai.token", "craftai.instance"};

    @Override
    public void apply(Project project) {
        project.getPluginManager().withPlugin("net.neoforged.moddev", plugin -> configure(project));
    }

    private void configure(Project project) {
        ModDevExtension neoForge = (ModDevExtension) project.getExtensions().getByName("neoForge");

        // No monorepo do CraftAI a ponte é um projeto irmão; fora dele vem do Maven local (ver o fim de configure).
        Project bridge = project.getRootProject().findProject(":bridge");
        if (bridge != null && bridge != project) {
            project.evaluationDependsOn(bridge.getPath());
            SourceSet bridgeMain = bridge.getExtensions().getByType(SourceSetContainer.class).getByName("main");
            neoForge.getMods().maybeCreate("craftai_bridge").sourceSet(bridgeMain);
        }

        // Cenários YAML → JSON validado. As runs ao vivo carregam todos (exceto _drafts/); a regressão só os aprovados.
        var compileScenarios = registerCompile(project, COMPILE_TASK, SCENARIO_OUTPUT, false,
                "Valida e compila os cenários de src/craftai/scenarios para as runs ao vivo.");
        var compileRegression = registerCompile(project, COMPILE_REGRESSION_TASK, REGRESSION_OUTPUT, true,
                "Compila só os cenários aprovados (manifesto, ADR-015); falha em 'teste modificado'.");

        project.getTasks().register("craftaiInit", InitTask.class, t -> {
            t.setGroup("craftai");
            t.setDescription("Prepara o projeto para agentes: .mcp.json, skill do Claude Code, AGENTS.md, modelo de spec e _drafts/.");
            t.getRootDirectory().set(project.getRootDir());
            t.getModuleDirectory().set(project.getProjectDir());
            t.getModulePath().set(project.getPath());
            t.getModId().set(project.provider(() -> modId(project, neoForge)));
            t.getMcpJar().set(project.getProviders().gradleProperty("craftai.mcpJar").orElse(
                    new java.io.File(System.getProperty("user.home"), ".craftai/craftai-mcp.jar").getAbsolutePath()));
            t.getForce().convention(false);
        });

        project.getTasks().register("craftaiApprove", ApproveScenariosTask.class, t -> {
            t.setGroup("craftai");
            t.setDescription("Ação humana: aprova cenários no manifesto (--scenario <id>, --revoke, --list). ADR-015.");
            t.getProjectDirectory().set(project.getLayout().getProjectDirectory());
            t.getSources().from(scenarioTree(project));
            t.getRevoke().convention(false);
            t.getListOnly().convention(false);
        });

        // Replay (HS-14.5): -Pcraftai.replay=<runId> reexecuta com os cenários e parâmetros registrados naquela execução.
        java.io.File runsDir = project.getLayout().getBuildDirectory().dir(RunRecord.RUNS_DIR).get().getAsFile();
        String replayId = project.getProviders().gradleProperty("craftai.replay").map(String::trim).getOrNull();
        com.google.gson.JsonObject replay = null;
        if (replayId != null && !replayId.isEmpty()) {
            try {
                replay = RunRecord.load(runsDir, replayId);
            } catch (IllegalArgumentException e) {
                throw new org.gradle.api.GradleException("CraftAI: " + e.getMessage());
            }
        }
        com.google.gson.JsonObject replayParams = replay == null ? new com.google.gson.JsonObject() : replay.getAsJsonObject("parameters");
        java.io.File scenarioDir = replay != null ? RunRecord.scenariosOf(runsDir, replayId)
                : project.getLayout().getBuildDirectory().dir(REGRESSION_OUTPUT).get().getAsFile();
        String tests = project.getProviders().gradleProperty("craftai.tests").getOrElse(
                replayParams.has("tests") ? replayParams.get("tests").getAsString() : "");
        String repeat = project.getProviders().gradleProperty("craftai.repeat").getOrElse(
                replayParams.has("repeat") ? replayParams.get("repeat").getAsString() : "");
        java.util.Map<String, String> jvmProps = new java.util.TreeMap<>();
        if (replayParams.has("jvmProps")) replayParams.getAsJsonObject("jvmProps").entrySet().forEach(en -> jvmProps.put(en.getKey(), en.getValue().getAsString()));
        jvmProps.putAll(extraProperties(project));
        boolean replaying = replay != null;

        neoForge.getRuns().create("craftaiGameTest", run -> {
            // Regressão sem IA (ADR-012/013): servidor GameTest que roda os cenários aprovados e sai.
            run.getType().set("gameTestServer");
            configureRun(project, run, "gametest");
            jvmProps.forEach((k, v) -> run.getSystemProperties().put(k, v)); // inclui as registradas, no replay
            run.getSystemProperties().put("craftai.scenarios", scenarioDir.getAbsolutePath());
            run.getSystemProperties().put("craftai.reportDir",
                    project.getLayout().getBuildDirectory().dir("craftai/gametest/scenarios").get().getAsFile().getAbsolutePath());
            run.programArgument("--report");
            run.programArgument(project.getLayout().getBuildDirectory().file(GAMETEST_REPORT).get().getAsFile().getAbsolutePath());
            // Opções nativas do servidor de GameTest: seleção (ex.: craftai_example:crusher/*) e repetição (flaky, HS-14.4).
            // O servidor de GameTest ignora --repeatCount sem seleção explícita.
            String selector = tests.isBlank() && !repeat.isBlank() ? "*:*" : tests.trim();
            if (!selector.isEmpty()) {
                run.programArgument("--tests");
                run.programArgument(selector);
            }
            if (!repeat.isBlank()) {
                run.programArgument("--repeatCount");
                run.programArgument(String.valueOf(Integer.parseInt(repeat.trim())));
            }
            // No replay os cenários vêm do registro: não recompila (nem barra por "teste modificado" de hoje).
            if (!replaying) run.taskBefore(compileRegression);
        });
        java.io.File reportDir = project.getLayout().getBuildDirectory().file(GAMETEST_REPORT).get().getAsFile().getParentFile();
        java.io.File scenarioReports = new java.io.File(reportDir, "scenarios");
        var htmlReport = project.getTasks().register("craftaiReport", ReportTask.class, t -> {
            t.setGroup("craftai");
            t.setDescription("Gera o relatório HTML da última regressão (build/craftai/gametest/report.html).");
            t.getScenarioReports().set(scenarioReports);
            t.getHtml().set(new java.io.File(reportDir, "report.html"));
            t.getRunsDirectory().set(runsDir);
            t.getScenarioDirectory().set(scenarioDir);
            java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
            params.put("tests", tests);
            params.put("repeat", repeat);
            params.put("includeUnapproved", replaying ? "" : project.getProviders().gradleProperty("craftai.includeUnapproved").getOrElse(""));
            params.put("tags", replaying ? "" : project.getProviders().gradleProperty("craftai.tags").getOrElse(""));
            params.put("replayOf", replaying ? replayId : "");
            t.getParameters().set(params);
            t.getJvmProps().set(jvmProps);
            java.util.Map<String, String> env = new java.util.LinkedHashMap<>();
            env.put("project", project.getPath());
            for (String key : new String[] {"minecraft_version", "neo_version"}) {
                Object v = project.findProperty(key);
                if (v != null) env.put(key, v.toString());
            }
            String commit = RunRecord.gitCommit(project.getRootDir());
            if (commit != null) env.put("gitCommit", commit);
            t.getEnvironment().set(env);
        });
        project.getTasks().matching(t -> t.getName().equals("runCraftaiGameTest")).configureEach(t -> {
            t.doFirst(task -> {
                reportDir.mkdirs(); // o GameTest não cria o diretório do --report
                java.io.File[] old = scenarioReports.listFiles();
                if (old != null) for (java.io.File f : old) f.delete();
            });
            t.finalizedBy(htmlReport);
        });
        project.getTasks().register("craftaiTest", t -> {
            t.setGroup("verification");
            t.setDescription("Regressão: roda os cenários aprovados num servidor GameTest headless (JUnit em build/"
                    + GAMETEST_REPORT + "). -Pcraftai.includeUnapproved=true inclui os não aprovados; -Pcraftai.tests=<seletor> "
                    + "filtra (ex.: meumod:crusher/*); -Pcraftai.tags=gui,!lento filtra por tags; -Pcraftai.repeat=N repete cada teste (instabilidade); -Pcraftai.replay=<run-id> "
                    + "reexecuta uma execução registrada em build/" + RunRecord.RUNS_DIR + ".");
            t.dependsOn("runCraftaiGameTest");
        });

        neoForge.getRuns().create("craftaiClient", run -> {
            run.client();
            configureRun(project, run, "client");
            run.taskBefore(compileScenarios);
        });
        neoForge.getRuns().create("craftaiServer", run -> {
            run.server();
            run.programArgument("--nogui");
            configureRun(project, run, "server");
            run.taskBefore(compileScenarios);
        });

        if (bridge != project) {
            // Classes da ponte disponíveis só no classpath das runs (localRuntime não é publicado).
            project.getConfigurations().maybeCreate("localRuntime");
            project.getConfigurations().getByName("runtimeClasspath")
                    .extendsFrom(project.getConfigurations().getByName("localRuntime"));
            if (bridge != null) {
                project.getDependencies().add("localRuntime", bridge);
            } else {
                // Mod de outro repositório: a ponte vem do Maven local (./gradlew craftaiInstallLocal no repo do CraftAI).
                project.getRepositories().mavenLocal(repo -> repo.content(c -> c.includeGroup("dev.craftai")));
                project.getDependencies().add("localRuntime", "dev.craftai:craftai-bridge:" + pluginVersion());
            }
        }
    }

    /** Versão deste plugin (= versão da ponte a injetar), gravada no build em craftai-plugin.properties. */
    static String pluginVersion() {
        try (var in = CraftAIPlugin.class.getResourceAsStream("/craftai-plugin.properties")) {
            var props = new java.util.Properties();
            if (in != null) props.load(in);
            return props.getProperty("version", "0.1.0-SNAPSHOT");
        } catch (java.io.IOException e) {
            return "0.1.0-SNAPSHOT";
        }
    }

    private static org.gradle.api.file.ConfigurableFileTree scenarioTree(Project project) {
        return project.fileTree(SCENARIO_SOURCE, tree -> {
            tree.include("**/*.yaml", "**/*.yml");
            tree.exclude("_drafts/**");
        });
    }

    private static org.gradle.api.tasks.TaskProvider<CompileScenariosTask> registerCompile(Project project, String name,
                                                                                           String output, boolean regression,
                                                                                           String description) {
        return project.getTasks().register(name, CompileScenariosTask.class, t -> {
            t.setGroup("craftai");
            t.setDescription(description);
            t.getSourceDirectory().set(project.getLayout().getProjectDirectory().dir(SCENARIO_SOURCE));
            t.getOutputDirectory().set(project.getLayout().getBuildDirectory().dir(output));
            t.getProjectDirectory().set(project.getLayout().getProjectDirectory());
            t.getSources().from(scenarioTree(project));
            t.getApprovalInputs().from(project.file(dev.craftai.scenario.ApprovalManifest.FILE));
            t.getApprovalInputs().from(project.fileTree("src/main/resources/data", tree -> tree.include("*/structure/**/*.nbt")));
            t.getApprovalInputs().from(project.fileTree(STRUCTURE_SOURCE, tree -> tree.include("**/*.nbt")));
            t.getRegression().set(regression);
            t.getIncludeUnapproved().set(project.getProviders().gradleProperty("craftai.includeUnapproved")
                    .map(Boolean::parseBoolean).orElse(false));
            t.getTags().set(project.getProviders().gradleProperty("craftai.tags").map(CraftAIPlugin::splitTags).orElse(java.util.List.of()));
        });
    }

    /** Id do mod: propriedade mod_id do template do NeoForge, senão o primeiro mod declarado (fora a ponte). */
    static String modId(Project project, ModDevExtension neoForge) {
        Object prop = project.findProperty("mod_id");
        if (prop != null) return prop.toString();
        return neoForge.getMods().getNames().stream().filter(n -> !n.equals("craftai_bridge")).findFirst().orElse(project.getName());
    }

    static java.util.List<String> splitTags(String raw) {
        return java.util.Arrays.stream(raw.split(",")).map(String::trim).filter(x -> !x.isEmpty()).toList();
    }

    static java.util.Map<String, String> extraProperties(Project project) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        String extra = project.getProviders().gradleProperty(EXTRA_PROPERTIES).getOrNull();
        if (extra != null && !extra.isBlank()) {
            String decoded = new String(java.util.Base64.getUrlDecoder().decode(extra.trim()), java.nio.charset.StandardCharsets.UTF_8);
            for (String line : decoded.split("\n")) {
                int eq = line.indexOf('=');
                if (eq > 0) out.put(line.substring(0, eq), line.substring(eq + 1));
            }
        }
        return out;
    }

    private void configureRun(Project project, RunModel run, String side) {
        run.getGameDirectory().set(project.getLayout().getProjectDirectory().dir("run/craftai/" + side));
        run.disableIdeRun();
        for (String key : FORWARDED_PROPERTIES) {
            Provider<String> value = project.getProviders().gradleProperty(key).orElse("");
            run.getSystemProperties().put(key, value);
        }
        run.getSystemProperties().put("craftai.side", side);
        run.getSystemProperties().put("craftai.scenarios",
                project.getLayout().getBuildDirectory().dir(SCENARIO_OUTPUT).get().getAsFile().getAbsolutePath());
        run.getSystemProperties().put("craftai.structures",
                project.getLayout().getProjectDirectory().dir(STRUCTURE_SOURCE).getAsFile().getAbsolutePath());
        // Registro das test instances (RegisterGameTestsEvent) também nas runs ao vivo: /test funciona no mundo.
        run.getSystemProperties().put("neoforge.enableGameTest", "true");
        // Propriedades extras pedidas pelo agente (ex.: flags de config/bugs do mod), em Base64 URL-safe de linhas k=v.
        extraProperties(project).forEach((k, v) -> run.getSystemProperties().put(k, v));
        // A saída do jogo é lida pelo servidor MCP como UTF-8 (no Windows o padrão seria o code page local).
        run.jvmArgument("-Dstdout.encoding=UTF-8");
        run.jvmArgument("-Dstderr.encoding=UTF-8");
    }
}
