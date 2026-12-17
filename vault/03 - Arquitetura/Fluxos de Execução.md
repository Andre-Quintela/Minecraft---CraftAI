---
tipo: arquitetura
status: aceito
tags: [craftai, tipo/arquitetura]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Casos de Uso]]", "[[Visão Geral da Arquitetura]]"]
---

# Fluxos de Execução

## F-1 — Exploração e validação (UC-01)
```mermaid
sequenceDiagram
    actor Dev
    participant A as Agente
    participant M as Servidor MCP
    participant S as Ponte Servidor
    participant C as Ponte Cliente
    Dev->>A: "Implemente o triturador"
    A->>A: Escreve spec + código
    A->>M: instance.start(persistent-client)
    M-->>A: Ready (ou erro de compilação)
    A->>M: world.open(test-world)
    A->>M: batch.execute([setBlock máquina, setBlock energia, setBlock baú])
    M->>S: batch.execute
    S-->>M: ok por ação
    A->>M: inventory.insert(máquina, minério x1)
    A->>M: time.freeze(); time.step(200)
    A->>M: inventory.read(baú)
    M-->>A: [pó x2]
    A->>M: client.screenshot(câmera em máquina)
    M->>C: screenshot
    C-->>M: arquivo .png
    M-->>A: caminho + imagem
    A->>A: Compara com a spec
```

## F-2 — Da exploração ao teste (UC-02)
```mermaid
sequenceDiagram
    participant A as Agente
    participant M as Servidor MCP
    participant G as Gradle
    participant H as Servidor headless
    A->>M: recording.toDraft(sessão)
    M-->>A: rascunho de cenário (YAML) + arena
    A->>A: Adiciona asserções tipadas, vincula à spec
    A->>M: scenario.run(rascunho, mode=ephemeral)
    M->>G: craftaiTest --scenario ...
    G->>H: inicia servidor dedicado com runner
    H-->>M: resultado por passo
    M-->>A: resumo (passou/falhou + evidências)
    Note over A: Desenvolvedor aprova → manifesto atualizado
```

## F-3 — Regressão em CI (UC-03)
```mermaid
sequenceDiagram
    participant CI
    participant G as Gradle
    participant H as Servidor headless
    CI->>G: ./gradlew craftaiTest
    G->>G: Verifica manifesto (cenários modificados?)
    G->>H: runGameTestServer com cenários aprovados
    H-->>G: resultados
    G-->>CI: JUnit XML + resumo + evidências como artefatos
```

## F-4 — Diagnóstico de falha (UC-04)
Detalhado em [[Diagnóstico e Pacote de Evidências]] e [[Limites de Iteração e Escalonamento]].
