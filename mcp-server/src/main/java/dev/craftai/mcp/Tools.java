package dev.craftai.mcp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.Methods;
import dev.craftai.protocol.RpcException;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Ferramentas MCP do CraftAI (vault: Catálogo de Ferramentas MCP). F0: ciclo de vida de instâncias; F1: mundo, inspeção e tempo. */
final class Tools {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final InstanceManager instances;
    private final AuditLog audit;
    private final McpConfig config;

    Tools(InstanceManager instances, AuditLog audit, McpConfig config) {
        this.instances = instances;
        this.audit = audit;
        this.config = config;
    }

    List<SyncToolSpecification> all() {
        List<SyncToolSpecification> tools = new ArrayList<>();
        tools.add(tool("instance_start",
                "Inicia uma instância do Minecraft com o mod do projeto (compila via Gradle e lança). "
                        + "type=client: cliente com servidor integrado, para exploração (abre a janela do jogo). "
                        + "type=server: servidor dedicado headless. Se já houver instância do mesmo tipo rodando, apenas a retorna. "
                        + "Erros de compilação voltam como BUILD_FAILED com arquivo:linha. Pode levar alguns minutos na primeira vez.",
                schema(prop("type", "string", "client (padrão) ou server", List.of("client", "server")),
                        prop("timeoutSeconds", "integer", "Limite para o jogo conectar (padrão 300)", null),
                        sysProps(), prop("resetWorld", "boolean", "Servidor: recria o mundo de teste do zero (padrão true). false preserva o mundo da execução anterior", null)),
                args -> {
                    Instance inst = instances.start(Instance.Type.parse(Json.str(args, "type", "client")), timeout(args),
                            sysProps(args), Json.bool(args, "resetWorld", true));
                    return status(inst, "Instância pronta.");
                }));
        tools.add(tool("instance_status",
                "Estado da instância atual: estado do ciclo de vida, versões (Minecraft, NeoForge, Java), mods carregados, "
                        + "se há mundo carregado e, em caso de crash, o caminho do crash report.",
                schema(),
                args -> status(instances.current(), null)));
        tools.add(tool("instance_stop",
                "Encerra a instância atual de forma graciosa (força o encerramento se não responder).",
                schema(),
                args -> status(instances.stop(), "Instância encerrada.")));
        tools.add(tool("instance_restart",
                "Encerra, recompila e relança a instância atual (mesmo tipo). Use após mudanças que hot-swap não cobre "
                        + "(novos blocos, itens, registros, assinaturas). A sessão MCP é mantida.",
                schema(prop("timeoutSeconds", "integer", "Limite para o jogo conectar (padrão 300)", null), sysProps(), prop("resetWorld", "boolean", "Servidor: recria o mundo de teste do zero (padrão true). false preserva o mundo da execução anterior", null)),
                args -> status(instances.restart(timeout(args), sysProps(args), Json.bool(args, "resetWorld", true)),
                        "Instância reiniciada.")));
        tools.add(tool("instance_logs",
                "Últimas linhas da saída da instância atual (Gradle + log do jogo). Use filter (regex) para reduzir o volume.",
                schema(prop("lines", "integer", "Quantidade de linhas (padrão 50, máximo 500)", null),
                        prop("filter", "string", "Regex aplicada às linhas antes do corte", null)),
                this::logs));
        addWorldTools(tools);
        return tools;
    }

    // ---------------------------------------------------------------- F1: mundo, inspeção, tempo

    private static final String POS_HELP = "Posição [x, y, z]";
    private static final String DIM_HELP = "Dimensão (padrão minecraft:overworld)";
    private static final String SIDE_HELP = "Lado da capability: up, down, north, south, east, west ou none (padrão none)";

    private void addWorldTools(List<SyncToolSpecification> tools) {
        tools.add(forward("world_get_blocks", Methods.WORLD_GET_BLOCKS,
                "Lê blocos (blockstate completo e tipo de block entity) numa posição (pos) ou região (from+to, inclusivo, até 32768 blocos). "
                        + "Ar é omitido por padrão. Use includeNbt para incluir o NBT das block entities.",
                schema(pos("pos"), pos("from"), pos("to"),
                        prop("includeAir", "boolean", "Incluir blocos de ar (padrão false)", null),
                        prop("includeNbt", "boolean", "Incluir NBT das block entities (padrão false)", null),
                        prop("limit", "integer", "Máximo de blocos retornados (padrão 256, máx. 1024)", null),
                        prop("dimension", "string", DIM_HELP, null))));
        tools.add(forward("world_set_blocks", Methods.WORLD_SET_BLOCKS,
                "Coloca blocos numa posição (pos) ou preenche uma região (from+to, até 32768 blocos). Block entities existentes "
                        + "são substituídos por novos (estado limpo; conteúdo descartado, a menos que dropContents=true). "
                        + "block aceita a sintaxe de comando: 'minecraft:stone', 'minecraft:furnace[facing=east]', "
                        + "'minecraft:chest{Items:[...]}'. Use 'minecraft:air' para remover.",
                schema(pos("pos"), pos("from"), pos("to"),
                        prop("block", "string", "Bloco com estado/NBT opcionais", null),
                        prop("dropContents", "boolean", "Derrubar o conteúdo dos block entities substituídos (padrão false)", null),
                        prop("dimension", "string", DIM_HELP, null)), "block"));
        tools.add(forward("world_get_entities", Methods.WORLD_GET_ENTITIES,
                "Lista entidades numa região (from+to) ou posição, opcionalmente filtrando por tipo (ex.: minecraft:item). "
                        + "Retorna uuid, tipo, posição, vida e item (para itens no chão).",
                schema(pos("pos"), pos("from"), pos("to"),
                        prop("type", "string", "Id do tipo de entidade", null),
                        prop("limit", "integer", "Máximo retornado (padrão 100)", null),
                        prop("dimension", "string", DIM_HELP, null))));
        tools.add(forward("inspect", Methods.INSPECT,
                "Visão consolidada de um bloco: blockstate, block entity, capabilities de itens (slots não vazios), "
                        + "energia (quantidade/capacidade) e fluidos, mais o NBT resumido. Ponto de partida para validar máquinas.",
                schema(pos("pos"), prop("side", "string", SIDE_HELP, null),
                        prop("includeNbt", "boolean", "Incluir NBT (padrão true)", null),
                        prop("dimension", "string", DIM_HELP, null)), "pos"));
        tools.add(forward("inventory_insert", Methods.ITEMS_INSERT,
                "Insere itens num bloco pela capability de itens (respeita as regras do mod, como faria um hopper/cano). "
                        + "Retorna quantos foram aceitos (moved).",
                schema(pos("pos"), prop("item", "string", "Id do item (ex.: minecraft:raw_iron)", null),
                        prop("count", "integer", "Quantidade (padrão 1)", null),
                        prop("slot", "integer", "Slot específico (padrão: qualquer)", null),
                        prop("side", "string", SIDE_HELP, null), prop("dimension", "string", DIM_HELP, null)), "pos", "item"));
        tools.add(forward("inventory_extract", Methods.ITEMS_EXTRACT,
                "Extrai itens de um bloco pela capability de itens (respeita as regras do mod). Informe item e/ou slot. "
                        + "Os itens extraídos são descartados. Retorna quantos saíram (moved).",
                schema(pos("pos"), prop("item", "string", "Id do item", null),
                        prop("count", "integer", "Quantidade (padrão 1)", null),
                        prop("slot", "integer", "Slot específico", null),
                        prop("side", "string", SIDE_HELP, null), prop("dimension", "string", DIM_HELP, null)), "pos"));
        tools.add(forward("energy_insert", Methods.ENERGY_INSERT,
                "Insere energia (FE) num bloco pela capability de energia. Retorna quanto foi aceito e o novo total.",
                schema(pos("pos"), prop("amount", "integer", "Quantidade de FE", null),
                        prop("side", "string", SIDE_HELP, null), prop("dimension", "string", DIM_HELP, null)), "pos", "amount"));
        tools.add(forward("energy_extract", Methods.ENERGY_EXTRACT,
                "Extrai energia (FE) de um bloco pela capability de energia. Retorna quanto saiu e o novo total.",
                schema(pos("pos"), prop("amount", "integer", "Quantidade de FE", null),
                        prop("side", "string", SIDE_HELP, null), prop("dimension", "string", DIM_HELP, null)), "pos", "amount"));
        tools.add(forward("command_run", Methods.COMMAND_RUN,
                "Executa um comando do jogo com permissão de operador e devolve a saída. Só funciona em mundos de teste do CraftAI. "
                        + "Prefira as ferramentas tipadas (world_*, inspect, time_control) quando existirem.",
                schema(prop("command", "string", "Comando, com ou sem '/'", null),
                        prop("dimension", "string", DIM_HELP, null)), "command"));
        tools.add(forward("time_control", Methods.TIME_CONTROL,
                "Controla o tempo do servidor (base de determinismo): freeze, unfreeze, step (avança 'ticks' com o jogo congelado), "
                        + "sprint (roda 'ticks' o mais rápido possível), rate (define ticks por segundo) ou query. "
                        + "Retorna frozen, gameTime e tickRate.",
                schema(prop("action", "string", "Ação", List.of("freeze", "unfreeze", "step", "sprint", "rate", "query")),
                        prop("ticks", "integer", "Ticks para step/sprint, ou TPS para rate", null)), "action"));
        String faceHelp = "Face do bloco clicada: up (padrão), down, north, south, east, west";
        tools.add(forward("player_use", Methods.PLAYER_USE,
                "Jogador simulado (FakePlayer, modo sobrevivência) clica com o botão direito num bloco, opcionalmente com um item "
                        + "na mão (sneak=true para agachado). Testa interações manuais do mod: inserir item com a mão, abrir/ativar, "
                        + "colocar bloco na face. Retorna o resultado, o item na mão depois e itens que o jogador recebeu.",
                schema(pos("pos"), prop("item", "string", "Item na mão (padrão: mão vazia)", null),
                        prop("count", "integer", "Quantidade do item na mão (padrão 1)", null),
                        prop("face", "string", faceHelp, null),
                        prop("sneak", "boolean", "Agachado (padrão false)", null),
                        prop("dimension", "string", DIM_HELP, null)), "pos"));
        tools.add(forward("player_break", Methods.PLAYER_BREAK,
                "Jogador simulado quebra o bloco em modo sobrevivência, opcionalmente segurando uma ferramenta "
                        + "(ex.: minecraft:iron_pickaxe). Os drops caem no mundo (use world_get_entities para vê-los).",
                schema(pos("pos"), prop("item", "string", "Ferramenta na mão (padrão: mão vazia)", null),
                        prop("face", "string", faceHelp, null),
                        prop("dimension", "string", DIM_HELP, null)), "pos"));
        tools.add(tool("wait_ticks",
                "Avança exatamente N ticks de jogo e só então responde. Por padrão (fast=true) roda os ticks o mais rápido "
                        + "possível e, se o jogo estava congelado, volta a congelar ao fim — ideal para deixar uma máquina "
                        + "processar e inspecionar de forma determinística. fast=false espera em ritmo normal (20 ticks/s).",
                schema(prop("ticks", "integer", "Ticks a avançar (máx. 72000)", null),
                        prop("fast", "boolean", "Avançar o mais rápido possível (padrão true)", null),
                        prop("timeoutSeconds", "integer", "Limite em segundos (padrão 120)", null)),
                args -> {
                    requireArgs(args, "ticks");
                    int timeoutS = Math.max(1, Math.min(3600, Json.integer(args, "timeoutSeconds", 120)));
                    JsonObject p = Json.obj("ticks", Json.integer(args, "ticks", 1), "timeoutMs", timeoutS * 1000,
                            "fast", Json.bool(args, "fast", true));
                    return asObject(instances.call(Methods.TIME_WAIT, p, Duration.ofSeconds(timeoutS + 5)));
                }));
        // ---- cliente
        tools.add(tool("world_open",
                "Cliente: cria e entra num mundo de teste singleplayer superflat (criativo, pacífico) em run/craftai/client/saves/. "
                        + "reset=true (padrão) recria do zero. Responde quando o jogador estiver no mundo. Exige instância client. "
                        + "Depois disso, todas as ferramentas de mundo operam no servidor integrado.",
                schema(prop("name", "string", "Nome do mundo (padrão craftai-test)", null),
                        prop("reset", "boolean", "Recriar do zero (padrão true)", null),
                        prop("seed", "integer", "Seed (padrão 0)", null)),
                args -> {
                    JsonObject p = args.deepCopy();
                    p.addProperty("timeoutMs", 150_000);
                    return asObject(instances.call(Methods.CLIENT_WORLD_OPEN, p, Duration.ofSeconds(160)));
                }));
        tools.add(forward("client_state", Methods.CLIENT_STATE,
                "Cliente: tela atual, se está no mundo, posição/orientação do jogador e progresso de renderização dos chunks.",
                schema()));
        tools.add(tool("screenshot",
                "Cliente: captura a tela do jogo (evidência visual). Opcional: posiciona a câmera em 'from' olhando para 'lookAt' "
                        + "(o jogador voa até lá). Espera os chunks renderizarem e oculta o HUD por padrão. Salva PNG em "
                        + "run/craftai/evidence/screenshots/ e, com inline=true (padrão), devolve a imagem para análise visual.",
                schema(pos("from"), pos("lookAt"),
                        prop("hideHud", "boolean", "Ocultar HUD (padrão true)", null),
                        prop("inline", "boolean", "Devolver a imagem na resposta (padrão true)", null),
                        prop("maxWidth", "integer", "Largura máxima (reduz por fator inteiro; padrão 1280)", null)),
                args -> {
                    JsonObject r = asObject(instances.call(Methods.CLIENT_SCREENSHOT, args, Duration.ofSeconds(30)));
                    if (Json.bool(args, "inline", true) && r.has("path")) {
                        try {
                            byte[] png = java.nio.file.Files.readAllBytes(java.nio.file.Path.of(r.get("path").getAsString()));
                            r.addProperty(IMAGE_KEY, java.util.Base64.getEncoder().encodeToString(png));
                        } catch (java.io.IOException e) {
                            r.addProperty("inlineError", e.toString());
                        }
                    }
                    return r;
                }));
        tools.add(tool("batch_execute",
                "Executa uma lista de ações numa única chamada, em ordem, e devolve o resultado de cada uma. "
                        + "Cada ação é {tool, args} com o nome de qualquer ferramenta de mundo/tempo deste servidor. "
                        + "Por padrão para no primeiro erro (stopOnError=false para continuar).",
                batchSchema(), this::batch));
    }

    private final Map<String, Function<JsonObject, JsonObject>> bodies = new LinkedHashMap<>();
    /** Chave interna: imagem PNG em Base64 que o wrapper converte em ImageContent. */
    private static final String IMAGE_KEY = "__imagePngBase64";

    private JsonObject batch(JsonObject args) {
        if (!args.has("actions") || !args.get("actions").isJsonArray()) {
            throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Informe 'actions': [{tool, args}].", null);
        }
        boolean stopOnError = !args.has("stopOnError") || args.get("stopOnError").getAsBoolean();
        JsonArray results = new JsonArray();
        int ok = 0;
        int failed = 0;
        for (JsonElement e : args.getAsJsonArray("actions")) {
            JsonObject action = e.getAsJsonObject();
            String name = Json.str(action, "tool", "");
            JsonObject actionArgs = action.has("args") && action.get("args").isJsonObject()
                    ? action.getAsJsonObject("args") : new JsonObject();
            Function<JsonObject, JsonObject> body = bodies.get(name);
            JsonObject r = Json.obj("tool", name);
            if (body == null || name.startsWith("instance_") || name.equals("batch_execute")) {
                r.addProperty("error", ErrorCode.INVALID_ARGUMENT.name());
                r.addProperty("message", "Ferramenta não permitida em lote: " + name);
            } else {
                try {
                    r.add("result", body.apply(actionArgs));
                } catch (ToolException ex) {
                    r.addProperty("error", ex.code.name());
                    r.addProperty("message", ex.getMessage());
                } catch (RpcException ex) {
                    r.addProperty("error", ex.code().name());
                    r.addProperty("message", ex.getMessage());
                }
            }
            results.add(r);
            if (r.has("error")) {
                failed++;
                if (stopOnError) break;
            } else {
                ok++;
            }
        }
        int total = args.getAsJsonArray("actions").size();
        return Json.obj("total", total, "ok", ok, "failed", failed, "skipped", total - ok - failed, "results", results);
    }

    private SyncToolSpecification forward(String name, String method, String description,
                                          Map<String, Object> inputSchema, String... required) {
        if (required.length > 0) inputSchema.put("required", List.of(required));
        return tool(name, description, inputSchema, args -> {
            requireArgs(args, required);
            return asObject(instances.call(method, args, Duration.ofSeconds(30)));
        });
    }

    private static void requireArgs(JsonObject args, String... names) {
        for (String n : names) {
            if (!Json.has(args, n)) {
                throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Parâmetro obrigatório ausente: " + n, null);
            }
        }
    }

    private static JsonObject asObject(JsonElement e) {
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : Json.obj("result", e);
    }

    private static Map.Entry<String, Map<String, Object>> pos(String name) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", "array");
        p.put("description", POS_HELP);
        p.put("items", Map.of("type", "integer"));
        p.put("minItems", 3);
        p.put("maxItems", 3);
        return Map.entry(name, p);
    }

    private static Map<String, Object> batchSchema() {
        Map<String, Object> action = new LinkedHashMap<>();
        action.put("type", "object");
        action.put("properties", Map.of(
                "tool", Map.of("type", "string", "description", "Nome da ferramenta (ex.: world_set_blocks)"),
                "args", Map.of("type", "object", "description", "Argumentos da ferramenta")));
        action.put("required", List.of("tool"));
        Map<String, Object> actions = new LinkedHashMap<>();
        actions.put("type", "array");
        actions.put("items", action);
        actions.put("description", "Ações em ordem");
        Map<String, Object> s = schema(prop("stopOnError", "boolean", "Parar no primeiro erro (padrão true)", null));
        @SuppressWarnings("unchecked")
        Map<String, Object> props = (Map<String, Object>) s.get("properties");
        props.put("actions", actions);
        s.put("required", List.of("actions"));
        return s;
    }

    // ---------------------------------------------------------------- implementações

    private JsonObject status(Instance inst, String message) {
        JsonObject out = new JsonObject();
        if (message != null) out.addProperty("message", message);
        if (inst == null) {
            out.addProperty("state", "NONE");
            out.addProperty("hint", "Nenhuma instância iniciada. Use instance_start.");
            return out;
        }
        JsonObject info = inst.info;
        if (inst.connection != null) {
            try {
                info = instances.call(Methods.GAME_INFO, new JsonObject(), Duration.ofSeconds(5)).getAsJsonObject();
                inst.info = info;
            } catch (ToolException ignored) {
                // usa a última informação conhecida
            }
        }
        out.addProperty("id", inst.id);
        out.addProperty("type", inst.type.wire());
        out.addProperty("state", inst.state.name());
        out.addProperty("connected", inst.connection != null);
        if (!inst.systemProperties.isEmpty()) out.add("systemProperties", GSON.toJsonTree(inst.systemProperties));
        out.addProperty("startedAt", inst.startedAt.toString());
        if (inst.readyAt != null) {
            out.addProperty("startupSeconds", Duration.between(inst.startedAt, inst.readyAt).toMillis() / 1000.0);
        }
        if (info != null) {
            out.addProperty("minecraftVersion", Json.str(info, "minecraftVersion", "?"));
            out.addProperty("neoforgeVersion", Json.str(info, "neoforgeVersion", "?"));
            out.addProperty("javaVersion", Json.str(info, "javaVersion", "?"));
            out.addProperty("worldLoaded", info.has("worldLoaded") && info.get("worldLoaded").getAsBoolean());
            out.addProperty("pid", inst.gamePid());
            JsonArray mods = new JsonArray();
            if (info.has("mods")) {
                for (JsonElement m : info.getAsJsonArray("mods")) {
                    JsonObject mod = m.getAsJsonObject();
                    String id = Json.str(mod, "id", "");
                    if (id.equals("minecraft") || id.equals("neoforge")) continue;
                    mods.add(id + " " + Json.str(mod, "version", ""));
                }
            }
            out.add("mods", mods);
        }
        if (inst.failureSummary != null) out.addProperty("failure", inst.failureSummary);
        if (inst.crashReportPath != null) out.addProperty("crashReport", inst.crashReportPath);
        if (inst.state == Instance.State.CRASHED) {
            out.addProperty("lastLines", String.join("\n", OutputAnalyzer.tail(inst.outputSnapshot(), 25)));
            out.addProperty("hint", "Leia o crash report, corrija o código e use instance_start.");
        }
        return out;
    }

    private JsonObject logs(JsonObject args) {
        Instance inst = instances.current();
        if (inst == null) {
            throw new ToolException(ErrorCode.NOT_READY, "Nenhuma instância iniciada.", "Use instance_start.");
        }
        int lines = Math.max(1, Math.min(500, Json.integer(args, "lines", 50)));
        String filter = Json.str(args, "filter", null);
        List<String> out = inst.outputSnapshot();
        if (filter != null && !filter.isBlank()) {
            try {
                Pattern p = Pattern.compile(filter);
                out = out.stream().filter(l -> p.matcher(l).find()).toList();
            } catch (PatternSyntaxException e) {
                throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Regex inválida: " + e.getDescription(), null);
            }
        }
        List<String> tail = OutputAnalyzer.tail(out, lines);
        return Json.obj("instance", inst.id, "returned", tail.size(), "matched", out.size(),
                "lines", String.join("\n", tail));
    }

    private static Map.Entry<String, Map<String, Object>> sysProps() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", "object");
        p.put("description", "Propriedades JVM (-D) extras para o jogo, ex.: {\"meumod.debug\": \"true\"}. "
                + "Em instance_restart, omitir mantém as atuais e {} limpa.");
        p.put("additionalProperties", Map.of("type", "string"));
        return Map.entry("systemProperties", p);
    }

    private static Map<String, String> sysProps(JsonObject args) {
        if (!args.has("systemProperties") || !args.get("systemProperties").isJsonObject()) return null;
        Map<String, String> out = new LinkedHashMap<>();
        args.getAsJsonObject("systemProperties").entrySet()
                .forEach(e -> out.put(e.getKey(), e.getValue().isJsonNull() ? "" : e.getValue().getAsString()));
        return out;
    }

    private static Duration timeout(JsonObject args) {
        int s = Json.integer(args, "timeoutSeconds", 0);
        return s > 0 ? Duration.ofSeconds(Math.min(s, 1800)) : null;
    }

    // ---------------------------------------------------------------- infraestrutura

    private SyncToolSpecification tool(String name, String description, Map<String, Object> inputSchema,
                                       Function<JsonObject, JsonObject> body) {
        bodies.put(name, body);
        McpSchema.Tool tool = McpSchema.Tool.builder().name(name).description(description).inputSchema(inputSchema).build();
        return SyncToolSpecification.builder().tool(tool).callHandler((exchange, request) -> {
            JsonObject args = GSON.toJsonTree(request.arguments() == null ? Map.of() : request.arguments()).getAsJsonObject();
            long t0 = System.nanoTime();
            Instance inst = instances.current();
            String instanceId = inst == null ? null : inst.id;
            try {
                JsonObject result = body.apply(args);
                audit.record(name, args, instanceId, "ok", (System.nanoTime() - t0) / 1_000_000);
                String image = null;
                if (result.has(IMAGE_KEY)) {
                    image = result.get(IMAGE_KEY).getAsString();
                    result.remove(IMAGE_KEY);
                }
                var builder = McpSchema.CallToolResult.builder().addTextContent(GSON.toJson(result)).isError(false);
                if (image != null) builder.addContent(new McpSchema.ImageContent(null, image, "image/png"));
                return builder.build();
            } catch (ToolException e) {
                audit.record(name, args, instanceId, e.code.name(), (System.nanoTime() - t0) / 1_000_000);
                JsonObject err = Json.obj("error", e.code.name(), "message", e.getMessage(),
                        "nextStep", e.nextStep, "details", e.details);
                return McpSchema.CallToolResult.builder().addTextContent(GSON.toJson(err)).isError(true).build();
            } catch (RpcException e) {
                audit.record(name, args, instanceId, e.code().name(), (System.nanoTime() - t0) / 1_000_000);
                JsonObject err = Json.obj("error", e.code().name(), "message", e.getMessage());
                return McpSchema.CallToolResult.builder().addTextContent(GSON.toJson(err)).isError(true).build();
            } catch (RuntimeException e) {
                audit.record(name, args, instanceId, "INTERNAL_ERROR", (System.nanoTime() - t0) / 1_000_000);
                JsonObject err = Json.obj("error", ErrorCode.INTERNAL_ERROR.name(), "message", e.toString());
                return McpSchema.CallToolResult.builder().addTextContent(GSON.toJson(err)).isError(true).build();
            }
        }).build();
    }

    @SafeVarargs
    private static Map<String, Object> schema(Map.Entry<String, Map<String, Object>>... props) {
        Map<String, Object> properties = new LinkedHashMap<>();
        for (var p : props) properties.put(p.getKey(), p.getValue());
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("type", "object");
        s.put("properties", properties);
        s.put("additionalProperties", false);
        return s;
    }

    private static Map.Entry<String, Map<String, Object>> prop(String name, String type, String description, List<String> enumValues) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", type);
        p.put("description", description);
        if (enumValues != null) p.put("enum", enumValues);
        return Map.entry(name, p);
    }

}
