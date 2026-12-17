---
tipo: epico
id: EP-03
fase: F0
prioridade: 3
status: backlog
tags: [craftai, tipo/epico, fase/f0]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-03 — Ciclo de vida de instâncias

## Objetivo
O MCP inicia, monitora, reinicia e encerra instâncias via Gradle ([[Ciclo de Vida de Instâncias]]).

## Requisitos cobertos
RF-01 a RF-05, RNF-01, RNF-08

## Decisões relacionadas
[[ADR-005 Topologias e Estratégia de Instâncias]] · [[ADR-006 Lançamento via Gradle do Projeto]]

## Histórias
### HS-03.1 — Como agente, quero iniciar a instância persistente com uma ferramenta
- [ ] `instance_start(persistent-client)` compila e lança o cliente; retorna `Ready` com versões.
- [x] Erro de compilação → `BUILD_FAILED` com as mensagens do compilador resumidas.

### HS-03.2 — Como agente, quero que a sessão sobreviva ao reinício do jogo
- [x] `instance_restart` encerra, recompila, relança e reconecta; a sessão MCP permanece a mesma.

### HS-03.3 — Como agente, quero saber quando o jogo travou ou crashou
- [x] Morte do processo → estado `Crashed` + crash report anexado na próxima resposta.
- [x] Encerramento gracioso com timeout e, depois, forçado (árvore de processos).

### HS-03.4 — Como agente, quero abrir um mundo de teste pronto
- [x] `world_open` cria ou abre mundo superflat de teste em `run/craftai/client/saves/` (servidor: mundo efêmero recriado a cada `instance_start`) ([[Isolamento de Mundos]]).

### HS-03.5 — Como desenvolvedor, quero medir o tempo de inicialização (spike)
- [ ] Medição documentada em [[Requisitos Não Funcionais]] (RNF-01 calibrado). *(medido: servidor dedicado pronto em 12–20 s com build incremental; restart ~17 s)*

## Dependências
[[EP-02 Protocolo da Ponte]] · [[Plugin Gradle]] (parte mínima neste épico)
