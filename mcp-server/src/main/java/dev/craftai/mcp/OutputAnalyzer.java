package dev.craftai.mcp;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extrai informação útil da saída do Gradle/jogo para devolver ao agente de forma compacta. */
final class OutputAnalyzer {
    private static final Pattern JAVAC_ERROR = Pattern.compile("^(.*\\.java):(\\d+): error: (.*)$");
    private static final Pattern CRASH_REPORT = Pattern.compile("(?:Crash report saved to|This crash report has been saved to):?\\s*(.+)$");

    private OutputAnalyzer() {}

    static boolean isBuildFailure(List<String> lines) {
        for (String l : lines) {
            if (JAVAC_ERROR.matcher(l.trim()).matches() || l.contains("Compilation failed") || l.contains("compileJava FAILED")) {
                return true;
            }
        }
        return false;
    }

    /** Erros de compilação no formato "arquivo:linha: mensagem" + linha de código, no máximo {@code max}. */
    static List<String> compileErrors(List<String> lines, int max) {
        java.util.LinkedHashSet<String> errors = new java.util.LinkedHashSet<>(); // o Gradle repete a saída do javac
        for (int i = 0; i < lines.size() && errors.size() < max; i++) {
            Matcher m = JAVAC_ERROR.matcher(lines.get(i).trim());
            if (m.matches()) {
                String code = i + 1 < lines.size() ? lines.get(i + 1).trim() : "";
                errors.add(m.group(1) + ":" + m.group(2) + ": " + m.group(3) + (code.isEmpty() ? "" : "\n    " + code));
            }
        }
        return new ArrayList<>(errors);
    }

    /** Seção "What went wrong" do Gradle, se houver. */
    static String gradleFailure(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        boolean in = false;
        for (String l : lines) {
            if (l.startsWith("* What went wrong:")) {
                in = true;
                continue;
            }
            if (in) {
                if (l.startsWith("* Try:") || l.startsWith("* Exception is:")) break;
                if (!l.isBlank()) sb.append(l.strip()).append('\n');
            }
        }
        return sb.toString().strip();
    }

    static String crashReportPath(List<String> lines) {
        for (int i = lines.size() - 1; i >= 0; i--) {
            Matcher m = CRASH_REPORT.matcher(lines.get(i));
            if (m.find()) return m.group(1).trim();
        }
        return null;
    }

    /** Resumo da causa a partir do crash report: "Description" + primeira linha da exceção (+ primeiro frame). */
    static String crashCause(java.nio.file.Path report) {
        try {
            List<String> lines = java.nio.file.Files.readAllLines(report);
            String description = null;
            for (int i = 0; i < lines.size(); i++) {
                String l = lines.get(i);
                if (l.startsWith("Description:")) description = l.substring("Description:".length()).trim();
                if (description != null && i + 1 < lines.size() && !l.isBlank() && !l.startsWith("Description:")
                        && !l.startsWith("\t") && !l.startsWith("//") && !l.startsWith("Time:")) {
                    // Primeiro frame fora do JDK: costuma apontar o código do mod.
                    String frame = "";
                    for (int j = i + 1; j < Math.min(lines.size(), i + 40); j++) {
                        String f = lines.get(j).trim();
                        if (!f.startsWith("at ")) break;
                        if (!f.contains("java.base/")) {
                            frame = f.replaceAll("^at (TRANSFORMER/)?[^/]+/", "at ").replaceAll(" ~\\[.*$", "");
                            break;
                        }
                    }
                    return description + " — " + l.trim() + (frame.isEmpty() ? "" : " " + frame);
                }
            }
            return description;
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    static List<String> tail(List<String> lines, int n) {
        return lines.subList(Math.max(0, lines.size() - n), lines.size());
    }
}
