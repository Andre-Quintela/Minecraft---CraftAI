package dev.craftai.scenario;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Relatório HTML autocontido de execuções de cenário (ADR-018, EP-16): resumo, um bloco por cenário com o passo que
 * falhou (esperado × obtido), todos os passos e o pacote de evidências (logs, blocos e entidades da arena no momento da
 * falha). Sem JavaScript nem recursos externos: abre direto do disco ou como artefato de CI.
 */
public final class HtmlReport {

    private HtmlReport() {}

    public static String render(String title, List<JsonObject> reports) {
        int passed = 0;
        for (JsonObject r : reports) if ("passed".equals(str(r, "status"))) passed++;
        int failed = reports.size() - passed;
        StringBuilder h = new StringBuilder(8192);
        h.append("<!DOCTYPE html>\n<html lang=\"pt-BR\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
                .append("<title>").append(esc(title)).append("</title><style>").append(CSS).append("</style></head><body>");
        h.append("<header><h1>").append(esc(title)).append("</h1><p class=\"meta\">Gerado em ")
                .append(esc(ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z"))))
                .append(" · CraftAI</p>");
        h.append("<div class=\"totals\"><span class=\"tot\"><b>").append(reports.size()).append("</b> cenário(s)</span>")
                .append("<span class=\"tot ok\"><b>").append(passed).append("</b> passaram</span>")
                .append("<span class=\"tot ").append(failed > 0 ? "bad" : "").append("\"><b>").append(failed).append("</b> falharam</span></div></header>");

        h.append("<main>");
        Map<String, int[]> stability = stability(reports);
        if (stability.values().stream().anyMatch(v -> v[0] > 1)) {
            h.append("<h2>Estabilidade (execuções repetidas)</h2><table class=\"index\"><thead><tr><th>Cenário</th><th>Execuções</th>")
                    .append("<th>Falhas</th><th>Taxa de falha</th><th>Diagnóstico</th></tr></thead><tbody>");
            for (Map.Entry<String, int[]> en : stability.entrySet()) {
                int runs = en.getValue()[0];
                int fails = en.getValue()[1];
                String verdict = fails == 0 ? "estável" : fails == runs ? "falha sempre" : "INSTÁVEL (flaky)";
                h.append("<tr class=\"").append(fails == 0 ? "ok" : "bad").append("\"><td>").append(esc(en.getKey())).append("</td><td class=\"num\">")
                        .append(runs).append("</td><td class=\"num\">").append(fails).append("</td><td class=\"num\">")
                        .append(String.format(java.util.Locale.ROOT, "%.1f%%", 100.0 * fails / runs)).append("</td><td>")
                        .append(verdict).append("</td></tr>");
            }
            h.append("</tbody></table>");
        }
        h.append("<table class=\"index\"><thead><tr><th>Resultado</th><th>Cenário</th><th>Regras</th><th>Ticks</th><th>Mensagem</th></tr></thead><tbody>");
        int i = 0;
        for (JsonObject r : reports) {
            boolean ok = "passed".equals(str(r, "status"));
            h.append("<tr class=\"").append(ok ? "ok" : "bad").append("\"><td>").append(badge(str(r, "status"))).append("</td><td><a href=\"#s")
                    .append(i++).append("\">").append(esc(str(r, "id"))).append("</a></td><td>").append(esc(join(r.get("covers"))))
                    .append("</td><td class=\"num\">").append(esc(str(r, "ticks"))).append("</td><td>").append(esc(str(r, "message"))).append("</td></tr>");
        }
        h.append("</tbody></table>");

        i = 0;
        for (JsonObject r : reports) {
            boolean ok = "passed".equals(str(r, "status"));
            h.append("<section id=\"s").append(i++).append("\" class=\"scenario ").append(ok ? "ok" : "bad").append("\"><h2>")
                    .append(badge(str(r, "status"))).append(' ').append(esc(str(r, "id"))).append("</h2>");
            h.append("<p>").append(esc(str(r, "message"))).append("</p>");
            if (r.has("failStreak") && r.get("failStreak").getAsInt() > 1) {
                h.append("<p class=\"streak\">Falha há <b>").append(r.get("failStreak").getAsInt()).append("</b> execuções seguidas")
                        .append(r.has("failingSince") ? " (desde " + esc(str(r, "failingSince")) + ")" : "").append(".</p>");
            }
            if (r.has("diagnosis") && r.get("diagnosis").isJsonArray()) {
                h.append("<ul class=\"diagnosis\">");
                for (JsonElement e : r.getAsJsonArray("diagnosis")) {
                    if (!e.isJsonObject()) continue;
                    h.append("<li><b>").append(esc(str(e.getAsJsonObject(), "kind"))).append(":</b> ")
                            .append(esc(str(e.getAsJsonObject(), "message"))).append("</li>");
                }
                h.append("</ul>");
            }
            if (r.has("failedStep") && r.get("failedStep").isJsonObject()) {
                JsonObject f = r.getAsJsonObject("failedStep");
                h.append("<div class=\"failure\"><h3>Passo que falhou: ").append(esc(str(f, "section"))).append('[').append(esc(str(f, "index")))
                        .append("] ").append(esc(str(f, "action"))).append(" (tick ").append(esc(str(f, "tick"))).append(")</h3>");
                if (f.has("results") && f.get("results").isJsonArray()) {
                    h.append("<table><thead><tr><th></th><th>Condição</th><th>Esperado</th><th>Obtido</th></tr></thead><tbody>");
                    for (JsonElement e : f.getAsJsonArray("results")) {
                        if (!e.isJsonObject()) continue;
                        JsonObject c = e.getAsJsonObject();
                        boolean cp = c.has("passed") && c.get("passed").getAsBoolean();
                        h.append("<tr class=\"").append(cp ? "ok" : "bad").append("\"><td>").append(cp ? "✔" : "✘").append("</td><td>")
                                .append(esc(str(c, "kind"))).append("</td><td><code>").append(esc(json(c.get("expected"))))
                                .append("</code></td><td><code>").append(esc(json(c.get("actual")))).append("</code>")
                                .append(c.has("message") ? " " + esc(str(c, "message")) : "").append("</td></tr>");
                    }
                    h.append("</tbody></table>");
                }
                h.append("</div>");
            }
            if (r.has("steps") && r.get("steps").isJsonArray()) {
                JsonArray steps = r.getAsJsonArray("steps");
                h.append("<details><summary>Passos (").append(steps.size()).append(")</summary><table><thead><tr><th>#</th><th>Ação</th>")
                        .append("<th>Status</th><th>Tick</th><th>Detalhe</th></tr></thead><tbody>");
                for (JsonElement e : steps) {
                    if (!e.isJsonObject()) continue;
                    JsonObject s = e.getAsJsonObject();
                    String detail = s.has("detail") ? json(s.get("detail")) : str(s, "message");
                    h.append("<tr class=\"").append("passed".equals(str(s, "status")) ? "" : "skipped".equals(str(s, "status")) ? "skip" : "bad")
                            .append("\"><td class=\"num\">").append(esc(str(s, "section"))).append('[').append(esc(str(s, "index"))).append("]</td><td>")
                            .append(esc(str(s, "action"))).append("</td><td>").append(esc(str(s, "status"))).append("</td><td class=\"num\">")
                            .append(esc(str(s, "tick"))).append("</td><td><code>").append(esc(detail)).append("</code></td></tr>");
                }
                h.append("</tbody></table></details>");
            }
            if (r.has("evidence") && r.get("evidence").isJsonObject()) evidence(h, r.getAsJsonObject("evidence"));
            h.append("</section>");
        }
        h.append("</main></body></html>\n");
        return h.toString();
    }

    /**
     * Execuções e falhas por cenário (id), em ordem de id. Com {@code --repeatCount N} cada cenário aparece N vezes; um
     * cenário que ora passa, ora falha é instável (flaky) — ver vault: Regressão e CI.
     */
    public static Map<String, int[]> stability(List<JsonObject> reports) {
        Map<String, int[]> out = new java.util.TreeMap<>();
        for (JsonObject r : reports) {
            int[] v = out.computeIfAbsent(str(r, "id"), k -> new int[2]);
            v[0]++;
            if (!"passed".equals(str(r, "status"))) v[1]++;
        }
        return out;
    }

    private static void evidence(StringBuilder h, JsonObject ev) {
        h.append("<details open><summary>Evidências no momento da falha (gameTime ").append(esc(str(ev, "gameTime"))).append(")</summary>");
        if (ev.has("screenshot") && ev.get("screenshot").isJsonPrimitive()) {
            String src = str(ev, "screenshot");
            h.append("<h4>Screenshot da arena</h4><a href=\"").append(esc(src)).append("\"><img class=\"shot\" src=\"").append(esc(src))
                    .append("\" alt=\"Arena no momento da falha\"></a>");
        } else if (ev.has("screenshotError")) {
            h.append("<p class=\"meta\">Screenshot indisponível: ").append(esc(str(ev, "screenshotError"))).append("</p>");
        }
        if (ev.has("changesSinceLastAction") && ev.get("changesSinceLastAction").isJsonObject()) changes(h, ev.getAsJsonObject("changesSinceLastAction"));
        JsonArray logs = ev.has("logs") && ev.get("logs").isJsonArray() ? ev.getAsJsonArray("logs") : new JsonArray();
        h.append("<h4>Logs WARN/ERROR durante o cenário (").append(logs.size()).append(")</h4>");
        if (logs.isEmpty()) h.append("<p class=\"meta\">Nenhum.</p>");
        else {
            h.append("<pre>");
            for (JsonElement e : logs) {
                JsonObject l = e.getAsJsonObject();
                h.append(esc("[" + str(l, "gameTime") + "] " + str(l, "level") + " " + str(l, "logger") + ": " + str(l, "message"))).append('\n');
                if (l.has("exception")) h.append("<span class=\"exc\">").append(esc(str(l, "exception"))).append("</span>\n");
            }
            h.append("</pre>");
        }
        JsonArray blocks = ev.has("blocks") && ev.get("blocks").isJsonArray() ? ev.getAsJsonArray("blocks") : new JsonArray();
        h.append("<h4>Blocos da arena (").append(esc(str(ev, "blocksTotal"))).append(", piso omitido)</h4><table><thead><tr><th>Posição</th>")
                .append("<th>Bloco</th><th>NBT</th></tr></thead><tbody>");
        for (JsonElement e : blocks) {
            JsonObject b = e.getAsJsonObject();
            h.append("<tr><td class=\"num\">").append(esc(json(b.get("pos")))).append("</td><td><code>").append(esc(str(b, "block")))
                    .append("</code></td><td><code>").append(esc(str(b, "nbt"))).append("</code></td></tr>");
        }
        h.append("</tbody></table>");
        JsonArray ents = ev.has("entities") && ev.get("entities").isJsonArray() ? ev.getAsJsonArray("entities") : new JsonArray();
        h.append("<h4>Entidades (").append(ents.size()).append(")</h4>");
        if (!ents.isEmpty()) {
            h.append("<table><thead><tr><th>Tipo</th><th>Item</th><th>Posição</th></tr></thead><tbody>");
            for (JsonElement e : ents) {
                JsonObject o = e.getAsJsonObject();
                h.append("<tr><td>").append(esc(str(o, "type"))).append("</td><td>").append(o.has("item") ? esc(str(o, "item") + " x" + str(o, "count")) : "")
                        .append("</td><td class=\"num\">").append(esc(json(o.get("pos")))).append("</td></tr>");
            }
            h.append("</tbody></table>");
        }
        h.append("</details>");
    }

    /** O que o mod mudou na arena entre a última ação do cenário e a falha (blocos, chaves de NBT e entidades). */
    private static void changes(StringBuilder h, JsonObject d) {
        JsonArray list = d.has("changes") && d.get("changes").isJsonArray() ? d.getAsJsonArray("changes") : new JsonArray();
        JsonObject ents = d.has("entities") && d.get("entities").isJsonObject() ? d.getAsJsonObject("entities") : new JsonObject();
        h.append("<h4>Mudanças desde a última ação do cenário (").append(esc(str(d, "changedBlocks"))).append(" bloco(s) em ")
                .append(esc(str(d, "ticks"))).append(" ticks").append(d.has("afterStep") ? ", após " + esc(str(d, "afterStep")) : "")
                .append(")</h4>");
        if (list.isEmpty() && ents.isEmpty()) {
            h.append("<p class=\"meta\">Nada mudou na arena.</p>");
            return;
        }
        if (!list.isEmpty()) {
            h.append("<table><thead><tr><th>Posição</th><th>Bloco</th><th>NBT (antes → depois)</th></tr></thead><tbody>");
            for (JsonElement e : list) {
                JsonObject c = e.getAsJsonObject();
                String block = c.has("before") ? str(c, "before") + " → " + str(c, "after") : str(c, "block");
                StringBuilder nbt = new StringBuilder();
                if (c.has("nbt") && c.get("nbt").isJsonObject()) {
                    for (var en : c.getAsJsonObject("nbt").entrySet()) {
                        if (nbt.length() > 0) nbt.append('\n');
                        nbt.append(en.getKey()).append(": ").append(en.getValue().isJsonPrimitive() ? en.getValue().getAsString() : json(en.getValue()));
                    }
                }
                h.append("<tr><td class=\"num\">").append(esc(json(c.get("pos")))).append("</td><td><code>").append(esc(block))
                        .append("</code></td><td><pre class=\"nbt\">").append(esc(nbt.toString())).append("</pre></td></tr>");
            }
            h.append("</tbody></table>");
            int total = Integer.parseInt(str(d, "changedBlocks").isEmpty() ? "0" : str(d, "changedBlocks"));
            if (total > list.size()) h.append("<p class=\"meta\">… e mais ").append(total - list.size()).append(" bloco(s).</p>");
        }
        if (!ents.isEmpty()) {
            h.append("<p>Entidades: ");
            boolean first = true;
            for (var en : ents.entrySet()) {
                if (!first) h.append(", ");
                first = false;
                h.append("<code>").append(esc(en.getKey())).append("</code> ").append(esc(en.getValue().getAsString()));
            }
            h.append("</p>");
        }
    }

    private static String badge(String status) {
        String cls = "passed".equals(status) ? "ok" : "bad";
        String label = switch (status == null ? "" : status) {
            case "passed" -> "PASSOU";
            case "failed" -> "FALHOU";
            case "timeout" -> "TEMPO ESGOTADO";
            case "error" -> "ERRO";
            default -> status == null ? "?" : status.toUpperCase(java.util.Locale.ROOT);
        };
        return "<span class=\"badge " + cls + "\">" + label + "</span>";
    }

    private static String str(JsonObject o, String k) {
        if (o == null || !o.has(k) || o.get(k).isJsonNull()) return "";
        JsonElement e = o.get(k);
        return e.isJsonPrimitive() ? e.getAsString() : e.toString();
    }

    private static String json(JsonElement e) {
        return e == null || e.isJsonNull() ? "" : e.toString();
    }

    private static String join(JsonElement arr) {
        if (arr == null || !arr.isJsonArray()) return "";
        StringBuilder sb = new StringBuilder();
        for (JsonElement e : arr.getAsJsonArray()) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(e.isJsonPrimitive() ? e.getAsString() : e.toString());
        }
        return sb.toString();
    }

    static String esc(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (char c : s.toCharArray()) {
            switch (c) {
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '&' -> sb.append("&amp;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    private static final String CSS = """
            :root{--ok:#1a7f37;--bad:#cf222e;--bg:#fff;--fg:#1f2328;--mut:#656d76;--line:#d0d7de;--soft:#f6f8fa}
            @media (prefers-color-scheme:dark){:root{--ok:#3fb950;--bad:#f85149;--bg:#0d1117;--fg:#e6edf3;--mut:#8d96a0;--line:#30363d;--soft:#161b22}}
            *{box-sizing:border-box}body{margin:0;font:14px/1.5 system-ui,-apple-system,"Segoe UI",sans-serif;background:var(--bg);color:var(--fg)}
            header,main{max-width:1200px;margin:0 auto;padding:16px 24px}h1{margin:0 0 4px;font-size:22px}h2{font-size:17px;margin:0 0 6px}
            h3{font-size:14px;margin:8px 0}h4{font-size:13px;margin:12px 0 4px;color:var(--mut)}.meta{color:var(--mut);margin:0}
            .totals{display:flex;gap:12px;margin-top:12px}.tot{padding:6px 12px;border:1px solid var(--line);border-radius:6px}
            .tot.ok b{color:var(--ok)}.tot.bad b{color:var(--bad)}
            table{width:100%;border-collapse:collapse;margin:6px 0}th,td{border-bottom:1px solid var(--line);padding:4px 8px;text-align:left;vertical-align:top}
            th{background:var(--soft);font-weight:600}td.num{font-variant-numeric:tabular-nums;white-space:nowrap}
            tr.bad td{color:var(--bad)}tr.skip td{color:var(--mut)}code,pre{font:12px/1.45 ui-monospace,Consolas,monospace;word-break:break-all}
            pre{background:var(--soft);padding:8px;border-radius:6px;white-space:pre-wrap}.exc{color:var(--bad)}
            .badge{display:inline-block;padding:1px 8px;border-radius:10px;font-size:11px;font-weight:700;color:#fff}
            .badge.ok{background:var(--ok)}.badge.bad{background:var(--bad)}
            .scenario{border:1px solid var(--line);border-left:4px solid var(--ok);border-radius:6px;padding:12px 16px;margin:16px 0}
            .scenario.bad{border-left-color:var(--bad)}.failure{background:var(--soft);border-radius:6px;padding:4px 12px;margin:8px 0}
            details{margin:8px 0}summary{cursor:pointer;font-weight:600}a{color:inherit}
            p.streak { color: var(--bad); }
            pre.nbt { margin: 0; padding: 0; background: none; white-space: pre-wrap; font-size: 12px; }
            img.shot { max-width: 100%; border: 1px solid var(--line, #8884); border-radius: 6px; }
ul.diagnosis { background: #f5a62322; border-left: 4px solid #f5a623; padding: .5em 1em .5em 2em; }
""";
}
