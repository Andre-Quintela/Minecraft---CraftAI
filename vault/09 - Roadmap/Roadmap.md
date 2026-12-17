---
tipo: roadmap
status: aceito
tags: [craftai, tipo/roadmap]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[Escopo do MVP]]", "[[Backlog (MOC)]]", "[[ADR-022 Screenshot Antecipada no Roadmap]]"]
---

# Roadmap

Fases com **critério de saída**, não datas fixas (projeto de uma pessoa, R-14). MVP = F0 a F2.

```mermaid
flowchart LR
    F0[F0 Fundação] --> F1[F1 Exploração<br/>+ screenshot]
    F1 --> F2[F2 Regressão e CI]
    F2 -->|MVP| F3[F3 Cliente completo]
    F3 --> F4[F4 Visual e ecossistema]
    F4 --> V1((1.0))
```

## F0 — Fundação
**Objetivo:** o agente inicia e encerra o jogo e conversa com a ponte.
- [[EP-01 Fundação do Monorepo e Build]] · [[EP-02 Protocolo da Ponte]] · [[EP-03 Ciclo de Vida de Instâncias]] · [[EP-04 Mod de Exemplo]]
- **Spikes:** tempo de inicialização via Gradle (RNF-01); biblioteca WebSocket no jogo (ADR-023).
- **Critério de saída:** pelo Claude Code, `instance_start` sobe o mod de exemplo, `instance_status` mostra versões e mods, erro de compilação volta legível, `instance_restart` reconecta sem perder a sessão.
- **Estado (2026-12-16):** ✅ concluída (validada por cliente MCP de teste ponta a ponta).

## F1 — Exploração (com screenshot)
**Objetivo:** o agente valida uma máquina sozinho (meta 1 de [[Métricas de Sucesso]]).
- [[EP-05 Primitivas de Mundo e Inspeção]] · [[EP-06 Jogador Simulado e Controle de Tempo]] · [[EP-07 Ponte Cliente Mínima e Screenshot]] · [[EP-08 Observabilidade e Resumo para o Agente]] · [[EP-09 Skills Básicas para Agentes]]
- **Critério de saída:** o agente executa o UC-01 do triturador de ponta a ponta, com screenshot, sem intervenção humana.
- **Estado (2026-12-16):** ferramentas prontas e validadas ponta a ponta (servidor e cliente com screenshot). Falta a prova
  com o agente real: uma sessão do Claude Code usando a skill no UC-01.

## F2 — Regressão e CI (fim do MVP)
**Objetivo:** suíte de regressão em CI (meta 2).
- [[EP-10 Formato de Cenário e Intérprete GameTest]] · [[EP-11 Asserções Tipadas]] · [[EP-12 Da Exploração ao Teste]] · [[EP-13 Testes Aprovados e Specs de Feature]] · [[EP-14 Regressão em CI e JUnit]]
- **Spikes:** cenário YAML via `/test` em 26.1; `/tick freeze` × GameTest (R-02).
- **Critério de saída:** UC-02 e UC-03 funcionando no mod de exemplo; CI verde com ≥ 5 cenários; taxa de flaky < 1% em 100 execuções; bugs plantados detectados.
- **Estado (2026-12-16):** localmente atendido: 7 arquivos / 10 instâncias de cenário, 180 execuções sem falha
  (`-Pcraftai.repeat=20`), 5/5 bugs plantados detectados, gravação → rascunho, manifesto de aprovados. Falta: rodar no
  CI real (repositório sem remoto) e aprovação humana dos cenários do mod de exemplo.
- **Estado (2026-12-17):** 9 arquivos / 12 instâncias (inclui GUI e persistência; spec do triturador 11/11 regras cobertas); **1000 execuções sem falha** com
  `-Pcraftai.repeat=100` (RNF-02 atendida localmente, ~1 min); `run.json` + `-Pcraftai.replay`; JSON Schema publicado;
  job de estabilidade semanal (`stability.yml`).

## F3 — Cliente completo
- [[EP-15 GUI Semântica]] · [[EP-16 Relatório HTML]] · [[EP-17 Sincronização Cliente-Servidor]]
- **Critério de saída:** cenário com GUI e sincronização rodando em CI com cliente headless.
- **Estado (2026-12-17):** EP-16 entregue (relatório HTML); EP-15 com a parte de servidor entregue (ferramentas `gui_*`,
  passos e condição `gui` em cenários, `crusher/gui.yaml` no GameTest). Também a GUI no cliente (`as: player`, screenshot da tela) e a checagem de sincronização cliente × servidor (EP-17).
  Evidências de falha completas: diff do que o mod mudou desde a última ação (pista `inert`) e contador de falhas
  consecutivas. Uso em mods de outros repositórios (`craftaiInstallLocal`, `docs/instalacao.md`).
  Pendente: cenários com cliente em CI (critério de saída).

## F4 — Visual e ecossistema
- [[EP-18 Golden Images]] · [[EP-19 API Pública de Inspetores]] · [[EP-20 Documentação e Comunidade]] · [[EP-21 Migração para 26.3]]
- **Critério de saída (1.0):** validação com um mod de terceiros (R-10); nome final; documentação pública; API estável.
