---
tipo: arquitetura
status: aceito
tags: [craftai, tipo/arquitetura, componente/protocolo]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-023 Protocolo JSON-RPC sobre WebSocket]]", "[[Sessões, Erros e Timeouts]]", "[[EP-02 Protocolo da Ponte]]"]
---

# Protocolo da Ponte

Comunicação entre o [[Servidor MCP]] e as pontes dentro do jogo. Transporte decidido em [[ADR-023 Protocolo JSON-RPC sobre WebSocket]].

## Handshake (como implementado na F0)
> **Emenda de implementação (2026-12-16):** a direção da conexão ficou **invertida** em relação ao rascunho original —
> o **servidor MCP hospeda o WebSocket** e a ponte conecta como cliente. Assim o jogo não abre nenhuma porta
> (menos superfície, ameaça T1 do [[Modelo de Ameaças]]) e não há callback de porta. Ver [[ADR-023 Protocolo JSON-RPC sobre WebSocket]].

```mermaid
sequenceDiagram
    participant MCP as Servidor MCP
    participant G as Gradle
    participant B as Ponte (no jogo)
    MCP->>MCP: Abre WebSocket em 127.0.0.1:porta efêmera, gera token da instância
    MCP->>G: gradlew :mod:runCraftaiServer|Client -Pcraftai.url -Pcraftai.token -Pcraftai.instance
    G->>B: Inicia o jogo com a ponte (-Dcraftai.*)
    B->>B: Recusa se produção; só aceita URL loopback
    B->>MCP: Conecta (header X-CraftAI-Token) — token inválido → HTTP 403
    B->>MCP: bridge.hello {protocolVersion, token, instance, gameInfo, state}
    MCP-->>B: ok (versão incompatível → PROTOCOL_MISMATCH e encerramento, RNF-10)
    B--)MCP: event.state {WORLD_LOADED | WORLD_UNLOADED | STOPPING}
```

- **Uma conexão por processo de jogo** (no cliente, a mesma conexão atende servidor integrado e cliente; cada método roteia para a server thread ou render thread).
- **Encerramento órfão:** se a conexão cair (MCP morto, por exemplo), a ponte encerra o jogo após `craftai.orphanShutdownSeconds` (padrão 5 s). O MCP encerra sozinho quando o stdin do cliente MCP fecha.
- Bibliotecas: ponte usa o cliente WebSocket do JDK (`java.net.http`, zero dependências no jogo); MCP usa Java-WebSocket.

## Métodos implementados
| Método | Fase | Observação |
|---|---|---|
| `bridge.hello` (ponte→MCP), `event.state` (notificação) | F0 | handshake e estado do mundo |
| `ping`, `game.info`, `game.stop` | F0 | versões, mods, PID; parada graciosa |
| `world.getBlocks`, `world.setBlocks`, `world.getEntities`, `world.inspect` | F1 | região até 32 768 blocos; força o carregamento (forceload) dos chunks tocados em mundo de teste |
| `items.insert/extract`, `energy.insert/extract` | F1 | via capabilities (API de transfer da NeoForge 26.1) em transação |
| `player.use`, `player.break` | F1 | FakePlayer em sobrevivência |
| `command.run` | F1 | só em mundo de teste (`run/craftai/`) → senão `NOT_TEST_WORLD` |
| `time.control`, `time.wait` | F1 | wait congelado = step exato com tick rate elevado; descongelado = sprint |

Lotes (`batch_execute`) são resolvidos **no servidor MCP** (uma chamada MCP → várias chamadas à ponte).

## Convenções
- Todo método tem **timeout** declarado; o padrão é 10 s, e operações longas (`time.sprint`, `scenario.run`) informam progresso.
- Erros em formato JSON-RPC com códigos próprios: `NOT_READY`, `NOT_TEST_WORLD`, `UNKNOWN_BLOCK`, `CHUNK_NOT_LOADED`, `TIMEOUT`, `GAME_CRASHED` ([[Sessões, Erros e Timeouts]]).
- Toda chamada executa na thread do jogo (server thread ou render thread), nunca na thread de rede.
- Respostas grandes (NBT, logs, imagens) são gravadas em `run/craftai/evidence/` e retornadas como referência (RNF-07).

## Questões abertas
- ~~Biblioteca WebSocket dentro do jogo~~ — resolvido: cliente WebSocket do JDK na ponte (direção invertida).
- Canal binário para screenshots ou somente arquivo + caminho.

## Lições da implementação
- Servidor dedicado sem jogadores **não simula chunk nenhum** (não há mais spawn chunks ativos): as ferramentas fazem forceload automático da área tocada, e o MCP grava `pause-when-empty-seconds=0`.
