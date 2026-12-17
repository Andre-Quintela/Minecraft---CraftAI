---
tipo: adr
id: ADR-023
status: aceito
decisoes_origem: [D40]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Protocolo da Ponte]]", "[[EP-02 Protocolo da Ponte]]"]
---

# ADR-023 — Protocolo da ponte: JSON-RPC 2.0 sobre WebSocket em localhost

## Status
Aceito (2026-12-16), aprovado pelo usuário após a entrevista.

## Contexto
O servidor MCP (externo) precisa conversar com duas pontes (servidor e cliente do jogo). Precisamos de requisição/resposta, notificações de eventos (logs, ticks) e facilidade de depuração.

## Decisão
**JSON-RPC 2.0 sobre WebSocket** em `127.0.0.1`, porta efêmera informada pelo jogo ao MCP, autenticado pelo token de sessão ([[ADR-019 Isolamento e Segurança da Ponte]]). Mensagens com versão de protocolo negociada no handshake.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens |
|---|---|---|
| JSON-RPC sobre WebSocket | Espelha a semântica do MCP; bidirecional; depurável | JSON é mais verboso |
| gRPC | Contratos tipados, streaming | Dependência pesada dentro do jogo; difícil de inspecionar |
| TCP com protocolo próprio | Leve | Reinventa framing e erros |
| HTTP REST + SSE | Simples | Dois canais; menos natural para RPC |

## Emenda de implementação (2026-12-16)
Mantida a decisão (JSON-RPC 2.0 sobre WebSocket em loopback com token), com a **direção invertida**: o **servidor MCP
hospeda** o WebSocket (porta efêmera) e a ponte conecta como cliente, enviando o token no header `X-CraftAI-Token` e
novamente em `bridge.hello`. Motivos: o jogo não abre porta (menor superfície), dispensa o callback de porta e a ponte
não precisa de biblioteca extra (usa `java.net.http.WebSocket` do JDK). Uma conexão por processo de jogo; a ponte encerra
o jogo se a conexão cair (instância órfã). Detalhes em [[Protocolo da Ponte]].

## Pontos a validar na implementação
- ~~Servidor WebSocket dentro do jogo: qual biblioteca?~~ Resolvido pela emenda: não há servidor no jogo.
- Screenshots: binário via WebSocket ou arquivo no disco + caminho?
