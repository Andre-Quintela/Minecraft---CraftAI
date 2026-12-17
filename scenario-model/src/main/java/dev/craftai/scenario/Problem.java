package dev.craftai.scenario;

/** Erro de validação de um cenário, com caminho JSON (ex.: {@code steps[2].insert.count}) e linha no YAML. */
public record Problem(String path, int line, String message) {
    @Override
    public String toString() {
        return (line > 0 ? "linha " + line + ", " : "") + (path.isEmpty() ? "" : path + ": ") + message;
    }
}
