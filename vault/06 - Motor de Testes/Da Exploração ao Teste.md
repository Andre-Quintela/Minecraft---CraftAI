---
tipo: testes
status: proposto
tags: [craftai, tipo/testes]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-003 Modos Exploratório e Regressão]]", "[[EP-12 Da Exploração ao Teste]]", "[[Arenas e Structure Templates]]"]
---

# Da Exploração ao Teste

O mecanismo que diferencia o CraftAI ([[ADR-003 Modos Exploratório e Regressão]]).

## Pipeline
```mermaid
flowchart LR
    T[trace.jsonl<br/>ações da sessão] --> F[Filtro<br/>remove leituras, tentativas falhas, ações desfeitas]
    F --> N[Normalização<br/>posições absolutas → relativas à arena]
    N --> A[Arena<br/>passos ou .nbt]
    N --> S[Passos de ação]
    O[Observações do agente<br/>leituras que confirmaram algo] --> C[Asserções candidatas]
    A & S & C --> D[Rascunho de cenário]
    D --> R[Agente refina]
    R --> V[Execução em instância limpa]
    V --> AP{Aprovação humana}
```

## Regras do gravador
- Só ações de **escrita** viram passos; leituras viram **asserções candidatas** (por exemplo, um `inventory_read` que retornou "pó x2" sugere `assert inventory contains pó x2`).
- Esperas em tempo real viram `assert_eventually` com limite = ticks observados + margem (configurável, padrão 10%).
- Ações em mundos fora da região da arena geram aviso.
- O rascunho é salvo em `_drafts/` e **nunca** sobrescreve um cenário aprovado.
- O rascunho precisa passar numa instância limpa antes de ser proposto para aprovação (prova de reprodutibilidade).
