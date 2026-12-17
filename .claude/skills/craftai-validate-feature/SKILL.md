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
  mundo plano limpo (superfície em y = -61, então coloque os blocos em y = -60).
- Visual, GUI ou render: `instance_start` com `type: "client"`, depois `world_open`.
- Se der `BUILD_FAILED`: corrija o código (arquivo:linha na resposta) e tente de novo.
- Mudou código Java? Use `instance_restart`. Assinaturas novas e registros exigem reinício.

## 3. Montar a arena e agir (com determinismo)
1. Comece com `time_control {action: "freeze"}`: nada anda sem você mandar.
2. Monte tudo num único `batch_execute` (`world_set_blocks`, `inventory_insert`, `energy_insert`...).
3. Avance o tempo com `wait_ticks {ticks: N}`. É exato e rápido.
4. Meça com `inspect` (capabilities + NBT), `world_get_blocks` e `world_get_entities` (drops).
5. Interações manuais: `player_use` (clique direito, `item`, `sneak`) e `player_break` (com `item` = ferramenta).
6. Use `command_run` só quando não houver ferramenta tipada.

Dicas:
- Meça a partir de um estado conhecido (inspecione antes e depois). Lembre que a ordem de tick entre blocos vizinhos
  pode custar 1 tick no início.
- Para casos de borda (saída quase cheia, energia parcial), prepare o estado direto por NBT:
  `world_set_blocks {block: "mod:maquina{energy:{energy:100},items:{...}}"}`.
- Bugs plantados ou flags do mod: `instance_start {systemProperties: {...}}`.

## 4. Evidência visual (quando a regra é visual)
`screenshot {from: [x,y,z], lookAt: [x,y,z]}` na instância client. A imagem volta na resposta e o PNG fica em
`run/craftai/evidence/screenshots/`.

## 5. Relatar
Para cada regra da spec, informe:
- **✅ / ❌ / ⚠️ não verificada**;
- **observado** (números medidos, tick) × **esperado** (valor da spec);
- **evidência** (resultado do inspect, caminho da screenshot).

Separe **fato observado**, **hipótese** e **sugestão**. Em falha, aponte o provável ponto no código.

## Regras inegociáveis
- Não altere a spec para o teste passar. Se a spec estiver errada, diga isso e pergunte.
- Depois de 3 tentativas de correção falhando na mesma regra, pare e entregue um diagnóstico com evidências.
- Erros com `GAME_CRASHED` trazem o crash report: leia o arquivo antes de corrigir.
- Encerre com `instance_stop` quando terminar.
