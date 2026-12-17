---
tipo: arquitetura
status: aceito
tags: [craftai, tipo/arquitetura]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-005 Topologias e Estratégia de Instâncias]]", "[[ADR-006 Lançamento via Gradle do Projeto]]", "[[EP-03 Ciclo de Vida de Instâncias]]"]
---

# Ciclo de Vida de Instâncias

Uma **instância** é um processo do jogo lançado e controlado pelo [[Servidor MCP]]. Tipos: `persistent-client` (exploração), `ephemeral-server` (regressão) e, a partir da F3, `ephemeral-client` (regressão com passos de cliente, headless em CI).

## Máquina de estados
```mermaid
stateDiagram-v2
    [*] --> Building: start()
    Building --> Launching: compilação ok
    Building --> Failed: erro de compilação
    Launching --> Connecting: processo iniciado
    Connecting --> Ready: handshake ok
    Connecting --> Failed: timeout / handshake recusado
    Ready --> WorldLoading: openWorld()
    WorldLoading --> InWorld: mundo pronto
    InWorld --> Ready: closeWorld()
    InWorld --> Reloading: hotswap() / reload()
    Reloading --> InWorld: aplicado
    Reloading --> Restarting: exige reinício
    InWorld --> Crashed: processo morreu
    Ready --> Crashed: processo morreu
    Crashed --> Restarting: restart()
    Restarting --> Building
    InWorld --> Stopping: stop()
    Ready --> Stopping: stop()
    Stopping --> [*]
    Failed --> [*]
```

## Regras
- **Erros de compilação** são devolvidos ao agente com a saída do Gradle (é o feedback mais comum do ciclo).
- **Crash:** o MCP coleta o crash report e o último trecho de log, e o anexa à próxima resposta.
- **Reinício necessário:** novos registros, mixins e mudanças de assinatura não se aplicam por hot-swap; a ponte informa o motivo.
- **Uma instância persistente por projeto**; instâncias efêmeras podem rodar em paralelo no futuro (pós-MVP).
- **Encerramento** gracioso com timeout, depois forçado (kill da árvore de processos).
