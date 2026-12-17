---
tipo: epico
id: EP-02
fase: F0
prioridade: 2
status: backlog
tags: [craftai, tipo/epico, fase/f0]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-02 — Protocolo da ponte

## Objetivo
MCP e ponte trocam mensagens autenticadas e versionadas ([[Protocolo da Ponte]]).

## Requisitos cobertos
RF-39, RNF-03, RNF-10

## Decisões relacionadas
[[ADR-023 Protocolo JSON-RPC sobre WebSocket]] · [[ADR-019 Isolamento e Segurança da Ponte]]

## Histórias
### HS-02.1 — Como arquiteto, quero escolher a biblioteca WebSocket dentro do jogo com base num spike
- [x] Resolvido sem spike: direção invertida (MCP hospeda, ponte conecta com o cliente WebSocket do JDK); registrado na emenda da ADR-023.

### HS-02.2 — Como servidor MCP, quero um handshake com versão e token
- [x] Ponte iniciada com token envia `bridge.hello` com versões e mods; o MCP valida token e versão (direção invertida, ver ADR-023).
- [x] Token errado ou ausente → conexão recusada (HTTP 403) e registrada.
- [x] Versão de protocolo incompatível → erro `PROTOCOL_MISMATCH` claro.

### HS-02.3 — Como usuário, quero que a ponte nunca rode fora de desenvolvimento
- [x] Sem as propriedades injetadas pelo plugin, a ponte fica inativa e registra aviso (e recusa em produção).
- [ ] Bind somente em `127.0.0.1` (teste automatizado).

### HS-02.4 — Como desenvolvedor da ponte, quero requisições executadas na thread do jogo com timeout
- [x] Requisição é agendada na thread correta e respondida após aplicação; excedido o timeout → `TIMEOUT`.

## Dependências
[[EP-01 Fundação do Monorepo e Build]]
