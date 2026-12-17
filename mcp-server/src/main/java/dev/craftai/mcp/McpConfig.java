package dev.craftai.mcp;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Configuração do servidor MCP.
 *
 * @param projectDir diretório raiz do build Gradle do mod (onde está o gradlew)
 * @param module     caminho Gradle do projeto do mod, ex. {@code :example-mod}; vazio = projeto raiz
 */
public record McpConfig(Path projectDir, String module) {

    static McpConfig fromArgs(String[] args) {
        Path project = Path.of(System.getProperty("user.dir"));
        String module = "";
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--project-dir" -> project = Path.of(args[++i]);
                case "--module" -> module = args[++i];
                default -> throw new IllegalArgumentException("Argumento desconhecido: " + args[i]
                        + "\nUso: java -jar craftai-mcp.jar [--project-dir <dir>] [--module <:projeto>]");
            }
        }
        project = project.toAbsolutePath().normalize();
        if (!Files.exists(project.resolve(isWindows() ? "gradlew.bat" : "gradlew"))) {
            throw new IllegalArgumentException("gradlew não encontrado em " + project + " (use --project-dir)");
        }
        if (!module.isEmpty() && !module.startsWith(":")) module = ":" + module;
        return new McpConfig(project, module);
    }

    /** Diretório do projeto do mod (onde ficam as runs). */
    Path moduleDir() {
        return module.isEmpty() ? projectDir : projectDir.resolve(module.substring(1).replace(':', '/'));
    }

    /** Diretório de trabalho do CraftAI para dados do MCP (logs, auditoria). */
    Path craftaiDir() {
        return moduleDir().resolve("run").resolve("craftai");
    }

    static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }
}
