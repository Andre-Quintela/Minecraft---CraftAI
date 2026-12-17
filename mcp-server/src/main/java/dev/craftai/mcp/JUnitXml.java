package dev.craftai.mcp;

import com.google.gson.JsonObject;
import dev.craftai.protocol.Json;
import java.util.List;

/** Relatório JUnit XML (vault: ADR-018) a partir dos relatórios de cenário. */
final class JUnitXml {
    private JUnitXml() {}

    static String write(String suite, List<JsonObject> reports) {
        long failures = reports.stream().filter(r -> "failed".equals(Json.str(r, "status", ""))).count();
        long errors = reports.stream().filter(r -> {
            String s = Json.str(r, "status", "");
            return s.equals("error") || s.equals("timeout");
        }).count();
        StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<testsuite name=\"").append(esc(suite)).append("\" tests=\"").append(reports.size())
                .append("\" failures=\"").append(failures).append("\" errors=\"").append(errors).append("\">\n");
        for (JsonObject r : reports) {
            String id = Json.str(r, "id", "?");
            double seconds = (r.has("ticks") ? r.get("ticks").getAsInt() : 0) / 20.0;
            sb.append("  <testcase classname=\"").append(esc(id.contains(":") ? id.substring(0, id.indexOf(':')) : "craftai"))
                    .append("\" name=\"").append(esc(id)).append("\" time=\"").append(seconds).append("\"");
            String status = Json.str(r, "status", "");
            String msg = Json.str(r, "message", "");
            if (status.equals("passed")) {
                sb.append("/>\n");
                continue;
            }
            sb.append(">\n");
            String tag = status.equals("failed") ? "failure" : "error";
            sb.append("    <").append(tag).append(" message=\"").append(esc(msg)).append("\" type=\"").append(status).append("\">")
                    .append(esc(r.has("failedStep") ? r.get("failedStep").toString() : msg)).append("</").append(tag).append(">\n");
            sb.append("  </testcase>\n");
        }
        sb.append("</testsuite>\n");
        return sb.toString();
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
