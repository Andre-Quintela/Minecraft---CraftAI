---
tipo: conceito
status: aceito
tags: [craftai, tipo/conceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-003 Modos Exploratório e Regressão]]", "[[Da Exploração ao Teste]]", "[[Topologias de Execução]]"]
---

# Modos de Uso: Exploratório × Regressão

Decisão em [[ADR-003 Modos Exploratório e Regressão]]. Esta nota compara os dois modos na prática.

| Aspecto | Exploratório | Regressão |
|---|---|---|
| Quem conduz | Agente, passo a passo via MCP | Runner determinístico |
| Instância | Persistente, cliente + servidor integrado | Efêmera, servidor dedicado headless (+ cliente headless quando houver passos de cliente) |
| Tempo | Real ou controlado | Sempre controlado (`/tick`) |
| Validação | Asserções + introspecção + visão do LLM | Só asserções tipadas ([[ADR-013 IA Não Reprova Regressão]]) |
| Saída | Trace de ações, evidências, **rascunho de cenário** | JUnit XML, resumo, relatório |
| Custo | Tokens e minutos | Segundos, sem IA |
| Onde roda | Máquina do desenvolvedor | Máquina do desenvolvedor e CI |

## Fluxo combinado
```mermaid
flowchart TD
    S[Spec de feature] --> X[Exploração pelo agente]
    X -->|trace gravado| R[Rascunho de cenário]
    R --> A[Agente refina asserções]
    A --> H{Aprovação humana}
    H -->|aprovado| M[Manifesto de aprovados]
    M --> CI[Regressão local e em CI]
    CI -->|falha| X
```
