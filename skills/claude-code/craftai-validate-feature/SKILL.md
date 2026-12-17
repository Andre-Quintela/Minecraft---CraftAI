---
name: craftai-validate-feature
description: Valida no jogo, via o servidor MCP do CraftAI, uma feature de um mod NeoForge contra a spec dela (docs/features/*.md) e entrega um relato com evidências. Use quando pedirem para testar, validar, verificar ou conferir no jogo um bloco, máquina, item ou mecânica do mod, ou depois de implementar/corrigir uma feature.
---

# Validar feature no jogo (UC-01)

Você conduz a validação; o CraftAI executa, observa e mede. Você não precisa pedir ao usuário que abra o jogo.

## 1. Entender o comportamento esperado
- Leia a spec em `docs/features/<feature>.md`. As regras R1, R2... são o que você vai verificar.
- Sem spec? Escreva um rascunho com regras verificáveis (dado / quando / então, em N ticks), mostre ao usuário e só
  então teste. Nunca invente comportamento esperado em silêncio.
- Leia a seção "Comportamentos explicitamente intencionais": isso **não** é bug.

## 2. Preparar a instância
- Lógica (máquinas, inventários, energia): `instance_start` com `type: "server"`. É rápido, headless e começa com um
  mundo plano limpo (chão de grama em y = -60 sobre pedra; coloque os blocos em y = -59).
- Visual, GUI ou render: `instance_start` com `type: "client"`, depois `world_open`.
- Se der `BUILD_FAILED`: corrija o código (arquivo:linha na resposta) e tente de novo.
- Mudou código Java? Use `instance_restart`. Assinaturas novas e registros exigem reinício.

## 3. Montar a arena e agir (com determinismo)
1. Comece com `time_control {action: "freeze"}`: nada anda sem você mandar.
2. Monte tudo num único `batch_execute` (`world_set_blocks`, `inventory_insert`, `energy_insert`...).
3. Avance o tempo com `wait_ticks {ticks: N}` (exato e rápido) ou, melhor, com
   `wait_until {conditions: [...], maxTicks: N}`: para no tick exato em que a condição passou e devolve esperado × obtido.
4. Meça com `check_conditions` (condições tipadas: `block`, `inventory`, `energy`, `fluid`, `entities`, `nbt`, `logs`, `gui`),
   `inspect` (capabilities + NBT), `world_get_blocks` e `world_get_entities` (drops). `snapshot_region` antes e
   `snapshot_diff` depois mostram tudo o que mudou. `events_poll {errorsOnly: true}` acusa exceções do mod.
5. Interações manuais: `player_use` (clique direito, `item`, `sneak`) e `player_break` (com `item` = ferramenta).
   GUI (lógica do menu, sem pixels): `gui_open {pos, inventory: [{item, count}]}` → `gui_click {slot, mode}`
   (`quick_move` = shift+clique) → `gui_state` (slots do bloco/jogador, cursor, data slots como progresso/energia) →
   `gui_close`. A resposta de `gui_open` mostra o índice de cada slot (a hotbar costuma ficar no fim). Nas condições,
   `{gui: {slot | carried | data, ...}}`; nos cenários, passos `gui_open`/`gui_click`/`gui_button`/`gui_close`.
   Para ver a tela de verdade (instância `client`): `gui_open {as: player}` → `screenshot {gui: true}`; aí `gui_state`
   traz `sync.inSync` (o cliente mostra o mesmo que o servidor calcula).
6. Persistência (o que é salvo no NBT): `block_reload {pos}` recria o block entity a partir do NBT salvo; inspecione
   antes e depois (no cenário, passo `reload`).
   Se `inspect` trouxer `inspector`, prefira esses campos nomeados (`status`, `progress`...) ao NBT cru: nas condições,
   `{inspector: {pos, field, equals | min | max}}`; ações de teste do mod com `inspector_action {pos, action, args}`
   (passo de cenário homônimo). Sem inspetor? Sugira ao usuário registrar um (guia `docs/inspetores.md` do CraftAI).
7. Use `command_run` só quando não houver ferramenta tipada.

Dicas:
- Meça a partir de um estado conhecido (inspecione antes e depois). Lembre que a ordem de tick entre blocos vizinhos
  pode custar 1 tick no início.
- Para casos de borda (saída quase cheia, energia parcial), prepare o estado direto por NBT:
  `world_set_blocks {block: "mod:maquina{energy:{energy:100},items:{...}}"}`.
- Bugs plantados ou flags do mod: `instance_start {systemProperties: {...}}`.

## 4. Evidência visual (quando a regra é visual)
`screenshot {from: [x,y,z], lookAt: [x,y,z]}` na instância client. A imagem volta na resposta e o PNG fica em
`run/craftai/evidence/screenshots/`.

## 5. Transformar o que validou em teste de regressão
Quando uma regra estiver verificada, registre-a como cenário para rodar sem IA (formato em
`vault/06 - Motor de Testes/Modelo de Cenário.md`; exemplos em `example-mod/src/craftai/scenarios/`):
1. Atalho: antes de explorar a regra, `recording_start {name}`; ao terminar, `recording_stop` e
   `recording_to_draft {id, spec, covers}`. O rascunho sai em `_drafts/` com posições relativas e asserções candidatas
   (valores observados). Remova as candidatas que não pertencem à regra.
   Montagem grande ou com NBT complexo? `arena_capture {from, to, name}` (inclua a grama em y = -60 como piso) devolve
   passos `set_block` ou grava uma `.nbt` e o trecho `arena: { structure: ... }`.
   Ou escreva à mão `src/craftai/scenarios/_drafts/<feature>/<regra>.yaml` com `spec`, `covers: [R1]`, `setup` e `steps`
   (posições relativas à arena, y = 0 é o piso). Prefira `assert_eventually`/`assert_never` com limites de ticks.
2. `scenario_validate {path}` até ficar válido (os erros trazem linha e caminho).
3. `scenario_run {path}` até passar. Na falha, o relatório traz o passo, esperado × obtido, `diagnosis` (pistas:
   `exception`, `setup`, `partial`, `inert`, `timing`) e, no `report.json`, `evidence.changesSinceLastAction`: o que o
   mod mudou sozinho na arena desde a última ação do cenário (nada mudou = o mod não reagiu).
4. Confirme que o cenário **pega o bug**: se o mod tiver flags de bug, rode com `instance_restart {systemProperties}`
   e veja o cenário falhar.
5. Mova o arquivo para fora de `_drafts/` e diga ao usuário que ele precisa revisar e aprovar com
   `./gradlew craftaiApprove --scenario <id>`. **Você nunca aprova**: não rode essa task nem edite `manifest.json`.

## 6. Relatar
Para cada regra da spec, informe:
- **✅ / ❌ / ⚠️ não verificada**;
- **observado** (números medidos, tick) × **esperado** (valor da spec);
- **evidência** (resultado do inspect, caminho da screenshot).

Separe **fato observado**, **hipótese** e **sugestão**. Em falha, aponte o provável ponto no código.

## Regras inegociáveis
- Não altere a spec para o teste passar. Se a spec estiver errada, diga isso e pergunte.
- Não edite cenários com `approval: approved` (veja `scenario_list`). Se um aprovado falhar, o defeito está no mod até
  prova em contrário; se o teste estiver errado, explique e peça revisão humana. `approval: modified` = alguém alterou
  um aprovado: avise o usuário.
- Depois de 3 tentativas de correção falhando na mesma regra, pare e entregue um diagnóstico com evidências.
- Erros com `GAME_CRASHED` trazem o crash report: leia o arquivo antes de corrigir.
- Encerre com `instance_stop` quando terminar.
