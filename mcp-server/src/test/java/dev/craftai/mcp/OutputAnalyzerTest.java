package dev.craftai.mcp;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OutputAnalyzerTest {

    private static final List<String> JAVAC = List.of(
            "> Task :example-mod:compileJava FAILED",
            "E:\\mod\\src\\main\\java\\a\\B.java:8: error: incompatible types: String cannot be converted to int",
            "    int x = \"t\";",
            "            ^",
            "1 error",
            "E:\\mod\\src\\main\\java\\a\\B.java:8: error: incompatible types: String cannot be converted to int",
            "    int x = \"t\";",
            "* What went wrong:",
            "Execution failed for task ':example-mod:compileJava'.",
            "> Compilation failed; see the compiler error output for details.",
            "* Try:");

    @Test
    void detectsBuildFailure() {
        assertTrue(OutputAnalyzer.isBuildFailure(JAVAC));
        assertFalse(OutputAnalyzer.isBuildFailure(List.of("[Server thread/INFO]: Done (0.4s)!")));
    }

    @Test
    void compileErrorsAreDeduplicatedAndIncludeCode() {
        List<String> errors = OutputAnalyzer.compileErrors(JAVAC, 10);
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).contains("B.java:8: incompatible types"));
        assertTrue(errors.get(0).contains("int x = \"t\";"));
    }

    @Test
    void gradleFailureSection() {
        String s = OutputAnalyzer.gradleFailure(JAVAC);
        assertTrue(s.startsWith("Execution failed for task ':example-mod:compileJava'."));
        assertFalse(s.contains("* Try"));
    }

    @Test
    void crashReportPath() {
        List<String> lines = List.of("blah", "#@!@# Game crashed! Crash report saved to: #@!@# C:\\run\\crash-reports\\crash-1.txt");
        assertTrue(OutputAnalyzer.crashReportPath(lines).endsWith("crash-1.txt"));
        assertNull(OutputAnalyzer.crashReportPath(List.of("ok")));
    }

    @org.junit.jupiter.api.Test
    void crashCauseApontaFrameDoMod() throws Exception {
        java.nio.file.Path f = java.nio.file.Files.createTempFile("crash", ".txt");
        java.nio.file.Files.write(f, java.util.List.of(
                "---- Minecraft Crash Report ----", "// Oops.", "", "Time: 2026-12-16", "Description: Unexpected error", "",
                "java.util.ConcurrentModificationException: null",
                "\tat java.base/java.util.ArrayList.removeIf(ArrayList.java:1776) ~[?:?] {}",
                "\tat TRANSFORMER/craftai_bridge@0.1.0-SNAPSHOT/dev.craftai.bridge.ClientOps.tickWaits(ClientOps.java:72) ~[craftai-bridge.jar:?] {}"));
        String cause = OutputAnalyzer.crashCause(f);
        org.junit.jupiter.api.Assertions.assertEquals(
                "Unexpected error — java.util.ConcurrentModificationException: null at dev.craftai.bridge.ClientOps.tickWaits(ClientOps.java:72)",
                cause);
    }
}
