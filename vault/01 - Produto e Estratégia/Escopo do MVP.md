---
tipo: escopo
status: aceito
tags: [craftai, tipo/escopo]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Roadmap]]", "[[Requisitos Funcionais]]", "[[Métricas de Sucesso]]"]
---

# Escopo do MVP

O **MVP** corresponde às fases **F0 a F2** do [[Roadmap]]: é o mínimo para atingir as metas de 3 meses ([[Métricas de Sucesso]]).

## Dentro do MVP
- NeoForge 26.1.x, um único loader ([[ADR-002 Alvo NeoForge 26.1]]).
- Servidor MCP externo em Java; ponte servidor; **ponte cliente mínima com screenshot** ([[ADR-022 Screenshot Antecipada no Roadmap]]).
- Iniciar, encerrar e reconectar instâncias via Gradle ([[Ciclo de Vida de Instâncias]]).
- Primitivas de mundo, inventários e capabilities, FakePlayer, controle de tempo, logs.
- Cenários declarativos sobre GameTest, asserções tipadas, gravação exploração → rascunho.
- Manifesto de testes aprovados; specs de feature.
- Resumo para o agente + JUnit XML + execução headless em CI.
- Plugin Gradle; skills básicas para Claude Code + `AGENTS.md`.
- [[Mod de Exemplo]] com máquinas de referência.

## Fora do MVP (com destino)
| Item | Destino |
|---|---|
| GUI semântica completa | F3 ([[EP-15 GUI Semântica]]) |
| Relatório HTML | F3 ([[EP-16 Relatório HTML]]) |
| Validação de sincronização cliente-servidor | F3 ([[EP-17 Sincronização Cliente-Servidor]]) |
| Golden images e cena de captura | F4 ([[EP-18 Golden Images]]) |
| API pública e estável de inspetores | F4 ([[EP-19 API Pública de Inspetores]]) |
| Migração para 26.3 | F4 ([[EP-21 Migração para 26.3]]) |
| Fabric, Forge, multi-versão | Pós-1.0, sem compromisso |
| Cliente conectado a servidor dedicado em rede | Pós-1.0 |
| Instância com modpack real (jar em launcher) | Pós-1.0 |
| Overlay in-game | Sem previsão |
| Execução de código arbitrário | **Nunca** ([[ADR-010 Granularidade de Ferramentas e Comandos]]) |
| Edição de código pelo CraftAI | **Nunca** ([[ADR-014 CraftAI Não Altera Código-fonte]]) |
