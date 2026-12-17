package dev.craftai.gradle;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;
import org.gradle.work.DisableCachingByDefault;

/**
 * {@code ./gradlew craftaiInit}: prepara o projeto do mod para agentes usarem o CraftAI. Cria o que falta e não
 * sobrescreve o que existe (exceto com {@code --force}):
 * <ul>
 *   <li>{@code .mcp.json} na raiz do build, com o servidor {@code craftai} (mescla com servidores já configurados);</li>
 *   <li>a skill {@code .claude/skills/craftai-validate-feature/SKILL.md} (Claude Code);</li>
 *   <li>a seção do CraftAI no {@code AGENTS.md} (outros agentes), entre marcadores;</li>
 *   <li>{@code docs/features/_TEMPLATE.md} e {@code src/craftai/scenarios/_drafts/}.</li>
 * </ul>
 */
@DisableCachingByDefault(because = "Gera arquivos no projeto do usuário")
public abstract class InitTask extends DefaultTask {
    static final String BEGIN = "<!-- craftai:begin -->";
    static final String END = "<!-- craftai:end -->";

    /** Raiz do build Gradle (onde ficam gradlew, .mcp.json, .claude e AGENTS.md). */
    @Internal
    public abstract Property<File> getRootDirectory();

    /** Diretório do projeto do mod (docs/features e src/craftai ficam aqui). */
    @Internal
    public abstract Property<File> getModuleDirectory();

    /** Caminho Gradle do projeto do mod (":" na raiz). */
    @Input
    public abstract Property<String> getModulePath();

    @Input
    public abstract Property<String> getModId();

    /** Jar do servidor MCP (padrão: ~/.craftai/craftai-mcp.jar, instalado por craftaiInstallLocal). */
    @Input
    public abstract Property<String> getMcpJar();

    @Input
    @Option(option = "force", description = "Sobrescreve a skill, a seção do AGENTS.md e a entrada craftai do .mcp.json.")
    public abstract Property<Boolean> getForce();

    @TaskAction
    public void init() throws IOException {
        Path root = getRootDirectory().get().toPath();
        Path module = getModuleDirectory().get().toPath();
        boolean force = getForce().getOrElse(false);
        List<String> done = new ArrayList<>();
        List<String> kept = new ArrayList<>();

        // .mcp.json
        Path mcp = root.resolve(".mcp.json");
        JsonObject cfg = Files.isRegularFile(mcp) ? JsonParser.parseString(Files.readString(mcp, StandardCharsets.UTF_8)).getAsJsonObject()
                : new JsonObject();
        if (!cfg.has("mcpServers") || !cfg.get("mcpServers").isJsonObject()) cfg.add("mcpServers", new JsonObject());
        JsonObject servers = cfg.getAsJsonObject("mcpServers");
        if (servers.has("craftai") && !force) {
            kept.add(".mcp.json (servidor craftai já configurado)");
        } else {
            JsonArray args = new JsonArray();
            args.add("-jar");
            args.add(getMcpJar().get().replace('\\', '/'));
            args.add("--project-dir");
            args.add(".");
            String modulePath = getModulePath().get();
            if (!modulePath.equals(":")) {
                args.add("--module");
                args.add(modulePath);
            }
            JsonObject server = new JsonObject();
            server.addProperty("command", "java");
            server.add("args", args);
            servers.add("craftai", server);
            Files.writeString(mcp, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(cfg) + "\n", StandardCharsets.UTF_8);
            done.add(".mcp.json");
        }

        // Skill do Claude Code
        writeResource("SKILL.md", root.resolve(".claude/skills/craftai-validate-feature/SKILL.md"), force, done, kept, null);

        // AGENTS.md (seção entre marcadores)
        Path agents = root.resolve("AGENTS.md");
        String section = resource("AGENTS-section.md");
        if (!Files.isRegularFile(agents)) {
            Files.writeString(agents, "# AGENTS.md\n\n" + section, StandardCharsets.UTF_8);
            done.add("AGENTS.md");
        } else {
            String text = Files.readString(agents, StandardCharsets.UTF_8);
            int b = text.indexOf(BEGIN);
            int e = text.indexOf(END);
            if (b >= 0 && e > b) {
                if (force) {
                    Files.writeString(agents, text.substring(0, b) + section.strip() + text.substring(e + END.length()), StandardCharsets.UTF_8);
                    done.add("AGENTS.md (seção do CraftAI atualizada)");
                } else {
                    kept.add("AGENTS.md (seção do CraftAI já existe)");
                }
            } else if (text.contains("CraftAI")) {
                kept.add("AGENTS.md (já menciona o CraftAI; sem marcadores, não alterado)");
            } else {
                Files.writeString(agents, text.stripTrailing() + "\n\n" + section, StandardCharsets.UTF_8);
                done.add("AGENTS.md (seção do CraftAI adicionada)");
            }
        }

        // Spec e rascunhos
        writeResource("_TEMPLATE.md", module.resolve("docs/features/_TEMPLATE.md"), false, done, kept, getModId().get());
        Path drafts = module.resolve(CraftAIPlugin.SCENARIO_SOURCE).resolve("_drafts");
        if (!Files.isDirectory(drafts)) {
            Files.createDirectories(drafts);
            Files.writeString(drafts.resolve(".gitkeep"), "", StandardCharsets.UTF_8);
            done.add(root.relativize(drafts).toString().replace('\\', '/') + "/");
        }

        getLogger().lifecycle("CraftAI: criado/atualizado: {}", done.isEmpty() ? "nada" : String.join(", ", done));
        if (!kept.isEmpty()) getLogger().lifecycle("CraftAI: mantido: {}{}", String.join(", ", kept), force ? "" : " (use --force para sobrescrever)");
        if (!new File(getMcpJar().get()).isFile()) {
            getLogger().warn("CraftAI: o servidor MCP não está em {}. No repositório do CraftAI rode ./gradlew craftaiInstallLocal "
                    + "(ou passe -Pcraftai.mcpJar=<caminho do craftai-mcp.jar>).", getMcpJar().get());
        }
        getLogger().lifecycle("CraftAI: abra o agente na pasta {} e aprove o servidor MCP 'craftai'. Comece escrevendo uma spec em "
                + "docs/features/<feature>.md.", root);
    }

    private void writeResource(String name, Path target, boolean force, List<String> done, List<String> kept, String modId) throws IOException {
        String rel = getRootDirectory().get().toPath().relativize(target).toString().replace('\\', '/');
        String content = resource(name);
        if (modId != null) content = content.replace("${modid}", modId);
        if (Files.isRegularFile(target)) {
            if (Files.readString(target, StandardCharsets.UTF_8).equals(content)) return; // já atualizado
            if (!force) {
                kept.add(rel + " (difere da versão do plugin)");
                return;
            }
        }
        Files.createDirectories(target.getParent());
        Files.writeString(target, content, StandardCharsets.UTF_8);
        done.add(rel);
    }

    private static String resource(String name) throws IOException {
        try (InputStream in = InitTask.class.getResourceAsStream("/craftai-init/" + name)) {
            if (in == null) throw new GradleException("Recurso do plugin ausente: craftai-init/" + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
