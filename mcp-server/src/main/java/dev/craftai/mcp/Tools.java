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

    private final SessionRecorder recorder;

    Tools(InstanceManager instances, AuditLog audit, McpConfig config) {
        this.instances = instances;
        this.audit = audit;
        this.config = config;
        this.recorder = new SessionRecorder(config.craftaiDir().resolve("sessions"));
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
        addRecordingTools(tools);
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
                        + "energia (quantidade/capacidade) e fluidos, mais o NBT resumido. Se o mod registrou um inspetor, traz "
                        + "'inspector' com campos nomeados (progress, recipe...) e as ações aceitas por inspector_action. Ponto de "
                        + "partida para validar máquinas.",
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
        tools.add(forward("block_reload", Methods.BLOCK_RELOAD,
                "Persistência: simula descarregar/recarregar o chunk para o block entity em pos — salva o NBT (como no disco), "
                        + "descarta a instância e cria outra a partir dele. Depois, inspect mostra o que sobreviveu (itens, energia, "
                        + "progresso). Mesmo que o passo de cenário 'reload'.",
                schema(pos("pos"), prop("dimension", "string", DIM_HELP, null)), "pos"));
        tools.add(forward("inspector_action", Methods.INSPECTOR_ACTION,
                "Executa uma ação registrada pelo mod no inspetor do block entity em pos (as ações disponíveis aparecem em "
                        + "inspect.inspector.actions), com argumentos opcionais. Retorna o resultado e os campos depois da ação. "
                        + "Mesmo que o passo de cenário 'inspector_action'.",
                schema(pos("pos"), prop("action", "string", "Nome da ação (ver inspect)", null),
                        Map.entry("args", Map.of("type", "object", "description", "Argumentos da ação, ex.: {\"value\": 150}")),
                        prop("dimension", "string", DIM_HELP, null)), "pos", "action"));
        tools.add(forward("gui_open", Methods.MENU_OPEN,
                "GUI semântica: abre o menu (AbstractContainerMenu) de um bloco para um jogador simulado dedicado, com o "
                        + "inventário semeado opcionalmente. Primeiro tenta o clique direito real com a mão vazia (código do mod); "
                        + "se o FakePlayer não abrir tela, cria o menu pelo MenuProvider do bloco. Retorna o tipo do menu, slots "
                        + "(role block/player, índice usado em gui_click), item no cursor e data slots (progresso, energia...). "
                        + "as: player (instância client) usa o jogador real: a tela abre no cliente, screenshot {gui: true} a "
                        + "captura e gui_state compara o menu do cliente com o do servidor (sync).",
                schema(pos("pos"), inventoryProp(),
                        prop("as", "string", "simulated (padrão, FakePlayer, funciona em server) ou player (jogador real do cliente)",
                                List.of("simulated", "player")),
                        prop("dimension", "string", DIM_HELP, null)), "pos"));
        tools.add(forward("gui_state", Methods.MENU_STATE,
                "Estado do menu aberto por gui_open: slots do bloco (sempre) e do jogador (não vazios, ou todos com "
                        + "includeEmpty), item no cursor e data slots. Use depois de wait_ticks para ver o progresso pela GUI.",
                schema(prop("includeEmpty", "boolean", "Incluir slots vazios do inventário do jogador (padrão false)", null),
                        prop("sync", "boolean", "Com as: player, comparar com o menu exibido no cliente (padrão true)", null),
                        prop("syncTimeoutMs", "integer", "Espera máxima pela convergência do cliente (padrão 2000)", null),
                        prop("dimension", "string", DIM_HELP, null))));
        tools.add(forward("gui_click", Methods.MENU_CLICK,
                "Clica num slot do menu aberto como o cliente faria (mesmo caminho do pacote de clique). mode: pickup "
                        + "(button 0 = esquerdo, 1 = direito), quick_move (shift+clique), swap (button = slot da hotbar 0-8, 40 = "
                        + "mão secundária), throw, pickup_all, clone, quick_craft. slot -999 = fora da janela (solta o cursor). "
                        + "Retorna o slot antes/depois, o cursor e o estado do menu.",
                schema(prop("slot", "integer", "Índice do slot no menu (de gui_state)", null),
                        prop("mode", "string", "Tipo de clique (padrão pickup)",
                                List.of("pickup", "quick_move", "swap", "throw", "pickup_all", "clone", "quick_craft")),
                        prop("button", "integer", "Botão/argumento do clique (padrão 0)", null),
                        prop("dimension", "string", DIM_HELP, null)), "slot"));
        tools.add(forward("gui_button", Methods.MENU_BUTTON,
                "Aciona um botão do menu (clickMenuButton, ex.: encantamento, corte do stonecutter, modos de máquina). "
                        + "Retorna se o menu aceitou e o estado.",
                schema(prop("id", "integer", "Id do botão", null), prop("dimension", "string", DIM_HELP, null)), "id"));
        tools.add(forward("gui_close", Methods.MENU_CLOSE,
                "Fecha o menu aberto (o item no cursor volta ao inventário, como no jogo) e devolve o inventário final do jogador.",
                schema(prop("dimension", "string", DIM_HELP, null))));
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
        // ---- cenários (F2)
        ScenarioTools scenarios = new ScenarioTools(instances, config);
        String scenarioSource = "Fonte: 'path' (YAML em " + ScenarioTools.SCENARIO_DIR + ", relativo ao módulo) ou 'content' (YAML inline, para rascunhos).";
        tools.add(tool("scenario_validate",
                "Valida um cenário (formato v1: craftai, id, arena, setup, steps com set_block/fill/insert/extract/energy_insert/"
                        + "use/break/gui_open/gui_click/gui_button/gui_close/wait/assert/assert_eventually/assert_never/stable/command, parameters) sem executar. Erros vêm com linha "
                        + "e caminho. " + scenarioSource,
                schema(prop("path", "string", "Arquivo do cenário", null), prop("content", "string", "YAML do cenário", null)),
                scenarios::validate));
        tools.add(tool("scenario_run",
                "Executa um cenário na instância ao vivo numa arena limpa (posições relativas à arena; y = 0 é o piso). Cada linha "
                        + "de 'parameters' roda como instância separada. Retorna passou/falhou por instância e, na falha, o passo com "
                        + "esperado × obtido; grava report.json e junit.xml em run/craftai/reports/. " + scenarioSource,
                schema(prop("path", "string", "Arquivo do cenário", null), prop("content", "string", "YAML do cenário", null),
                        pos("origin"), prop("verbose", "boolean", "Incluir o resultado de todos os passos (padrão false)", null),
                        prop("screenshotOnFailure", "boolean", "Instância client: fotografar a arena quando um cenário falha (padrão true)", null)),
                scenarios::run));
        tools.add(tool("scenario_list",
                "Lista os cenários do módulo (" + ScenarioTools.SCENARIO_DIR + ", rascunhos em _drafts/) com ids das instâncias "
                        + "e se são válidos.",
                schema(), scenarios::list));

        // ---- snapshots
        tools.add(forward("snapshot_region", Methods.WORLD_SNAPSHOT,
                "Guarda o estado de uma região (blocos, NBT das block entities, entidades) com um nome, para comparar depois "
                        + "com snapshot_diff. Útil para descobrir tudo o que uma ação mudou.",
                schema(pos("pos"), pos("from"), pos("to"), prop("name", "string", "Nome (padrão 'default')", null),
                        prop("dimension", "string", DIM_HELP, null))));
        tools.add(forward("snapshot_diff", Methods.WORLD_DIFF,
                "Compara a região de um snapshot com o estado atual: blocos alterados (antes → depois), chaves de NBT alteradas "
                        + "e variação de entidades/itens no chão.",
                schema(prop("name", "string", "Nome do snapshot (padrão 'default')", null),
                        prop("limit", "integer", "Máximo de mudanças listadas (padrão 100)", null),
                        prop("dimension", "string", DIM_HELP, null))));

        // ---- condições tipadas
        tools.add(forward("check_conditions", Methods.WORLD_CHECK,
                "Avalia agora condições tipadas e devolve, para cada uma, passed + esperado × obtido. " + CONDITION_HELP,
                conditionSchema(false)));
        tools.add(tool("wait_until",
                "Avança o tempo até TODAS as condições passarem (avaliadas ao fim de cada tick) ou até maxTicks, e para "
                        + "exatamente no tick em que passaram. Com o jogo congelado é exato e rápido. Retorna satisfied, ticks "
                        + "decorridos e esperado × obtido. Não satisfazer não é erro (satisfied=false). " + CONDITION_HELP,
                conditionSchema(true),
                args -> {
                    requireArgs(args, "maxTicks");
                    if (!Json.has(args, "condition") && !Json.has(args, "conditions")) {
                        throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Informe 'condition' ou 'conditions'.", null);
                    }
                    int timeoutS = Math.max(1, Math.min(3600, Json.integer(args, "timeoutSeconds", 120)));
                    JsonObject p = args.deepCopy();
                    p.remove("timeoutSeconds");
                    p.addProperty("timeoutMs", timeoutS * 1000);
                    return asObject(instances.call(Methods.TIME_WAIT_UNTIL, p, Duration.ofSeconds(timeoutS + 5)));
                }));
        tools.add(forward("events_poll",
                Methods.EVENTS_POLL,
                "Eventos relevantes do jogo desde o último poll: mensagens WARN/ERROR do log e exceções (com gameTime). "
                        + "Chame depois de agir para descobrir erros silenciosos do mod.",
                schema(prop("errorsOnly", "boolean", "Só ERROR/FATAL (padrão false)", null),
                        prop("after", "integer", "Cursor (seq) a partir do qual ler; padrão: desde o último poll", null),
                        prop("limit", "integer", "Máximo de eventos (padrão 50)", null))));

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
                        prop("hideHud", "boolean", "Ocultar HUD (padrão true; false com gui)", null),
                        prop("gui", "boolean", "Capturar a tela aberta (GUI de gui_open {as: player}) sem mover a câmera", null),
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

    // ---------------------------------------------------------------- F2: da exploração ao teste (EP-12)

    // ---------------------------------------------------------------- Resources (com ferramenta equivalente, RNF-14)

    static final String GUIDE = """
            # CraftAI — guia curto para o agente
            1. Spec primeiro: docs/features/<feature>.md (regras R1, R2...). spec_coverage mostra regras sem cenário.
            2. instance_start {type: server} (lógica) ou client + world_open (visual). Mudou Java? instance_restart.
            3. time_control freeze → monte com batch_execute → wait_ticks N / wait_until → meça com check_conditions/inspect.
               Mundo de teste plano: chão de grama em y = -60 (coloque blocos em y = -59).
               GUI: gui_open {pos, inventory} → gui_click {slot, mode} → gui_state (slots, cursor, data slots) → gui_close.
            4. Para virar regressão: recording_start → explore → recording_stop → recording_to_draft (rascunho em _drafts/),
               ou escreva o YAML; scenario_validate → scenario_run até passar; confirme que pega o bug.
            5. Aprovar é humano: ./gradlew craftaiApprove --scenario <id>. Nunca edite cenários approved nem manifest.json.
            6. Relate por regra: ✅/❌/não verificada, observado × esperado, evidência. Pare após 3 tentativas falhas.
            7. instance_stop ao terminar.
            """;

    List<io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification> resources() {
        SpecCoverage coverage = new SpecCoverage(config);
        ScenarioTools scenarios = new ScenarioTools(instances, config);
        return List.of(
                resource("craftai://guide", "guide", "Guia curto de uso do CraftAI para o agente", "text/markdown", () -> GUIDE),
                resource("craftai://specs", "specs", "Specs de feature (docs/features) e cobertura de cada regra por cenários "
                        + "aprovados, não aprovados e rascunhos", "application/json", () -> GSON.toJson(coverage.compute())),
                resource("craftai://scenarios", "scenarios", "Cenários do módulo com instâncias e estado de aprovação",
                        "application/json", () -> GSON.toJson(scenarios.list(new JsonObject()))),
                resource("craftai://scenario-schema", "scenario-schema", "JSON Schema do formato de cenário v1 (passos, campos e "
                        + "famílias de condição); scenario_validate continua sendo a autoridade", "application/schema+json",
                        dev.craftai.scenario.ScenarioSchema::json));
    }

    private static io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification resource(
            String uri, String name, String description, String mime, java.util.function.Supplier<String> content) {
        McpSchema.Resource r = McpSchema.Resource.builder().uri(uri).name(name).description(description).mimeType(mime).build();
        return new io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification(r, (exchange, req) ->
                new McpSchema.ReadResourceResult(List.of(new McpSchema.TextResourceContents(uri, mime, content.get()))));
    }

    private void addRecordingTools(List<SyncToolSpecification> tools) {
        SpecCoverage coverage = new SpecCoverage(config);
        tools.add(tool("spec_coverage",
                "Cobertura das specs de feature (docs/features/*.md): para cada regra (R1, R2...), os cenários que a cobrem "
                        + "(aprovados, não aprovados, rascunhos) e a lista de regras sem cenário. Mesmo conteúdo do Resource craftai://specs.",
                schema(), args -> coverage.compute()));
        tools.add(tool("scenario_schema",
                "JSON Schema (draft 2020-12) do formato de cenário v1: passos, campos e famílias de condição. Mesmo conteúdo do "
                        + "Resource craftai://scenario-schema e de docs/schema/scenario-v1.schema.json. Para validar, use scenario_validate.",
                schema(), args -> dev.craftai.scenario.ScenarioSchema.generate()));
        tools.add(tool("guide", "Guia curto de uso do CraftAI (mesmo conteúdo do Resource craftai://guide).", schema(),
                args -> Json.obj("guide", GUIDE)));
        tools.add(tool("recording_start",
                "Começa a gravar a sessão exploratória: cada chamada de ferramenta (inclusive dentro de batch_execute e através de "
                        + "reinícios) vai para run/craftai/sessions/<id>/trace.jsonl. Grave com o jogo congelado para o rascunho "
                        + "reproduzir os ticks exatamente.",
                schema(prop("name", "string", "Nome curto da sessão (ex.: crusher-r1)", null)),
                args -> recorder.start(Json.str(args, "name", null))));
        tools.add(tool("recording_stop", "Encerra a gravação ativa e informa quantas chamadas foram gravadas.", schema(),
                args -> recorder.stop()));
        tools.add(tool("arena_capture",
                "Captura a montagem de uma região como arena de cenário (ADR-025): até maxStepBlocks blocos vira passos set_block "
                        + "(com estado e NBT); acima disso, structure template .nbt em src/craftai/structures/<ns>/<caminho>.nbt (fora do "
                        + "jar do mod) com resumo textual. Inclua a camada do chão: ela vira o piso da arena. Retorna o trecho YAML.",
                schema(pos("from"), pos("to"), prop("name", "string", "Id da estrutura, se virar .nbt (ex.: meumod:arenas/crusher_powered)", null),
                        prop("mode", "string", "auto (padrão), steps ou structure", List.of("auto", "steps", "structure")),
                        prop("maxStepBlocks", "integer", "Limite de blocos para gerar passos em vez de .nbt (padrão 32)", null),
                        prop("overwrite", "boolean", "Sobrescrever .nbt existente (padrão false)", null),
                        prop("dimension", "string", DIM_HELP, null)),
                this::captureArena));
        tools.add(tool("recording_to_draft",
                "Converte uma gravação em rascunho de cenário YAML em src/craftai/scenarios/_drafts/: posições viram relativas a "
                        + "uma arena calculada, esperas viram wait, leituras (inspect, world_get_entities, check_conditions, "
                        + "wait_until) viram asserções candidatas com os valores observados. Valida o YAML gerado. Revise e rode "
                        + "scenario_run antes de propor aprovação ao humano.",
                schema(prop("id", "string", "Id do cenário (namespace:caminho, ex.: meumod:crusher/r1)", null),
                        prop("recording", "string", "Id da gravação (padrão: a última)", null),
                        prop("title", "string", "Título do cenário", null),
                        prop("spec", "string", "Spec (ex.: docs/features/crusher.md)", null),
                        prop("covers", "array", "Regras cobertas (ex.: [\"R1\"])", null),
                        prop("overwrite", "boolean", "Sobrescrever rascunho existente (padrão false)", null)),
                this::toDraft));
    }

    private JsonObject captureArena(JsonObject args) {
        if (!(Json.has(args, "from") && Json.has(args, "to"))) {
            throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Informe from e to (região a capturar).",
                    "Inclua a camada do chão (grama em y = -60 no mundo de teste) para ela virar o piso da arena.");
        }
        JsonObject r = asObject(instances.call(Methods.WORLD_CAPTURE, args, Duration.ofSeconds(60)));
        StringBuilder yaml = new StringBuilder();
        JsonArray size = r.getAsJsonArray("arenaSize");
        if ("structure".equals(Json.str(r, "mode", ""))) {
            String id = Json.str(r, "structure", "");
            String ns = id.substring(0, id.indexOf(':'));
            String path = id.substring(id.indexOf(':') + 1);
            java.nio.file.Path file = config.moduleDir().resolve(dev.craftai.scenario.ApprovalManifest.STRUCTURES_DIR)
                    .resolve(ns).resolve(path + ".nbt").normalize();
            if (!file.startsWith(config.moduleDir())) throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Nome de estrutura inválido: " + id, null);
            if (java.nio.file.Files.exists(file) && !Json.bool(args, "overwrite", false)) {
                throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Estrutura já existe: " + file,
                        "Use overwrite=true (se um cenário aprovado a usa, ele passa a 'teste modificado') ou outro nome.");
            }
            try {
                java.nio.file.Files.createDirectories(file.getParent());
                java.nio.file.Files.write(file, java.util.Base64.getDecoder().decode(r.remove("nbtBase64").getAsString()));
            } catch (java.io.IOException e) {
                throw new ToolException(ErrorCode.INTERNAL_ERROR, "Falha ao gravar " + file + ": " + e.getMessage(), null);
            }
            r.addProperty("file", config.moduleDir().relativize(file).toString().replace('\\', '/'));
            yaml.append("arena: { structure: ").append(id).append(" }   # tamanho ").append(size).append('\n');
        } else {
            yaml.append("arena: { size: ").append(size).append(" }\n").append("setup:\n");
            for (JsonElement st : r.getAsJsonArray("steps")) {
                JsonObject body = st.getAsJsonObject().getAsJsonObject("set_block");
                yaml.append("  - set_block: ").append(GSON_COMPACT.toJson(body)).append('\n');
            }
            r.remove("steps");
        }
        r.addProperty("yaml", yaml.toString());
        r.addProperty("nextStep", "Cole o trecho 'yaml' no cenário (posições relativas ao canto mínimo da região; y = 0 é o piso).");
        return r;
    }

    private static final com.google.gson.Gson GSON_COMPACT = new com.google.gson.GsonBuilder().disableHtmlEscaping().create();

    private JsonObject toDraft(JsonObject args) {
        requireArgs(args, "id");
        String id = Json.str(args, "id", "");
        if (!dev.craftai.scenario.ScenarioFormat.ID.matcher(id).matches()) {
            throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Id inválido: " + id, "Use namespace:caminho em minúsculas, ex.: meumod:crusher/r1.");
        }
        String recording = Json.str(args, "recording", null);
        if (recording == null) recording = recorder.lastId();
        if (recording == null) {
            throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Nenhuma gravação encontrada.", "Use recording_start, explore e recording_stop.");
        }
        List<String> covers = new ArrayList<>();
        if (args.has("covers") && args.get("covers").isJsonArray()) args.getAsJsonArray("covers").forEach(c -> covers.add(c.getAsString()));
        DraftGenerator.Draft d = DraftGenerator.generate(recorder.load(recording), recording, id,
                Json.str(args, "title", null), Json.str(args, "spec", null), covers);
        java.nio.file.Path file = config.moduleDir().resolve(ScenarioTools.SCENARIO_DIR).resolve("_drafts")
                .resolve(id.substring(id.indexOf(':') + 1) + ".yaml").normalize();
        if (java.nio.file.Files.exists(file) && !Json.bool(args, "overwrite", false)) {
            throw new ToolException(ErrorCode.INVALID_ARGUMENT, "Rascunho já existe: " + file, "Use overwrite=true ou outro id.");
        }
        try {
            java.nio.file.Files.createDirectories(file.getParent());
            java.nio.file.Files.writeString(file, d.yaml(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new ToolException(ErrorCode.INTERNAL_ERROR, "Falha ao gravar " + file + ": " + e.getMessage(), null);
        }
        String rel = config.moduleDir().relativize(file).toString().replace('\\', '/');
        var compiled = dev.craftai.scenario.ScenarioCompiler.compile(d.yaml(), rel);
        JsonArray problems = new JsonArray();
        compiled.problems().forEach(p -> problems.add(p.toString()));
        JsonArray notes = new JsonArray();
        d.notes().forEach(notes::add);
        return Json.obj("draft", rel, "recording", recording, "steps", d.steps(), "valid", compiled.ok(),
                "problems", problems.isEmpty() ? null : problems, "notes", notes.isEmpty() ? null : notes,
                "arenaOrigin", Json.pos(d.origin()[0], d.origin()[1], d.origin()[2]),
                "arenaSize", Json.pos(d.size()[0], d.size()[1], d.size()[2]),
                "nextStep", "Revise o arquivo (asserções candidatas usam valores observados), rode scenario_run {path: \"" + rel
                        + "\"} e, passando, mova-o para fora de _drafts/ e peça ao humano: ./gradlew craftaiApprove --scenario " + id);
    }

    private final Map<String, Function<JsonObject, JsonObject>> bodies = new LinkedHashMap<>();

    private static JsonObject withoutImage(JsonObject result) {
        if (result == null || !result.has(IMAGE_KEY)) return result;
        JsonObject copy = result.deepCopy();
        copy.remove(IMAGE_KEY);
        return copy;
    }

    /** gameTime da resposta, quando houver (auditoria). */
    private static Long tickOf(JsonObject result) {
        if (result == null) return null;
        for (String k : new String[] {"gameTime", "tick"}) {
            if (result.has(k) && result.get(k).isJsonPrimitive() && result.getAsJsonPrimitive(k).isNumber()) return result.get(k).getAsLong();
        }
        return null;
    }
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
                    JsonObject res = body.apply(actionArgs);
                    r.add("result", res);
                    recorder.record(name, actionArgs, withoutImage(res), null);
                } catch (ToolException ex) {
                    r.addProperty("error", ex.code.name());
                    r.addProperty("message", ex.getMessage());
                    recorder.record(name, actionArgs, null, ex.code.name());
                } catch (RpcException ex) {
                    r.addProperty("error", ex.code().name());
                    r.addProperty("message", ex.getMessage());
                    recorder.record(name, actionArgs, null, ex.code().name());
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

    private static final String CONDITION_HELP = "Condição = objeto com UMA família: "
            + "{block:{pos,is?,properties?,air?}} | {inventory:{pos,side?,slot?,item?,empty?,N}} | {energy:{pos,side?,N}} | "
            + "{fluid:{pos,side?,tank?,fluid?,empty?,N}} (mB) | "
            + "{entities:{from,to | pos,radius?, type?, item?, N}} (padrão ≥1) | {nbt:{pos,path:'a.b[0].c',equals?|N}} | "
            + "{logs:{level?:ERROR|WARN, regex?, N}} (padrão: nenhum) | "
            + "{gui:{open?, type?, slot?|carried:true|data:i, item?, empty?, N}} (menu aberto por gui_open) | "
            + "{inspector:{pos, field:'progress'|'a.b', equals?(número/texto/booleano)|N}} (campos do inspetor do mod, ver inspect). "
            + "N = equals|min|max|less_than|greater_than. "
            + "\"not\": true inverte. Posições absolutas (ou relativas a 'origin').";

    private static Map<String, Object> conditionSchema(boolean withWait) {
        Map<String, Object> cond = new LinkedHashMap<>();
        cond.put("type", "object");
        cond.put("description", "Condição tipada (ver descrição da ferramenta)");
        Map<String, Object> s = schema(pos("origin"), prop("dimension", "string", DIM_HELP, null));
        @SuppressWarnings("unchecked")
        Map<String, Object> props = (Map<String, Object>) s.get("properties");
        props.put("condition", cond);
        props.put("conditions", Map.of("type", "array", "items", cond, "description", "Várias condições (todas precisam passar)"));
        if (withWait) {
            props.put("maxTicks", Map.of("type", "integer", "description", "Limite de ticks (obrigatório, máx. 72000)"));
            props.put("fast", Map.of("type", "boolean", "description", "Avançar o mais rápido possível (padrão true)"));
            props.put("timeoutSeconds", Map.of("type", "integer", "description", "Limite em segundos de relógio (padrão 120)"));
            s.put("required", List.of("maxTicks"));
        }
        return s;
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
                audit.record(name, args, instanceId, "ok", (System.nanoTime() - t0) / 1_000_000, tickOf(result));
                recorder.record(name, args, withoutImage(result), null);
                String image = null;
                if (result.has(IMAGE_KEY)) {
                    image = result.get(IMAGE_KEY).getAsString();
                    result.remove(IMAGE_KEY);
                }
                var builder = McpSchema.CallToolResult.builder().addTextContent(GSON.toJson(result)).isError(false);
                if (image != null) builder.addContent(new McpSchema.ImageContent(null, image, "image/png"));
                return builder.build();
            } catch (ToolException e) {
                audit.record(name, args, instanceId, e.code.name(), (System.nanoTime() - t0) / 1_000_000, null);
                recorder.record(name, args, null, e.code.name());
                JsonObject err = Json.obj("error", e.code.name(), "message", e.getMessage(),
                        "nextStep", e.nextStep, "details", e.details);
                return McpSchema.CallToolResult.builder().addTextContent(GSON.toJson(err)).isError(true).build();
            } catch (RpcException e) {
                audit.record(name, args, instanceId, e.code().name(), (System.nanoTime() - t0) / 1_000_000, null);
                recorder.record(name, args, null, e.code().name());
                JsonObject err = Json.obj("error", e.code().name(), "message", e.getMessage());
                return McpSchema.CallToolResult.builder().addTextContent(GSON.toJson(err)).isError(true).build();
            } catch (RuntimeException e) {
                audit.record(name, args, instanceId, "INTERNAL_ERROR", (System.nanoTime() - t0) / 1_000_000, null);
                recorder.record(name, args, null, "INTERNAL_ERROR");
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

    private static Map.Entry<String, Map<String, Object>> inventoryProp() {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("type", "object");
        item.put("properties", Map.of(
                "item", Map.of("type", "string", "description", "Id do item"),
                "count", Map.of("type", "integer", "description", "Quantidade (padrão 1)"),
                "slot", Map.of("type", "integer", "description", "Slot do inventário 0-35 (padrão: a posição na lista)")));
        item.put("required", List.of("item"));
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", "array");
        p.put("description", "Inventário inicial do jogador (substitui o atual). Ex.: [{item: minecraft:raw_iron, count: 16}]");
        p.put("items", item);
        return Map.entry("inventory", p);
    }

    private static Map.Entry<String, Map<String, Object>> prop(String name, String type, String description, List<String> enumValues) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", type);
        p.put("description", description);
        if (enumValues != null) p.put("enum", enumValues);
        if (type.equals("array")) p.put("items", Map.of("type", "string"));
        return Map.entry(name, p);
    }

}
