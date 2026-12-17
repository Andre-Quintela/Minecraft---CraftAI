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

## Implementação (2026-12-16)
Ferramentas `recording_start`, `recording_stop` e `recording_to_draft` (classes `SessionRecorder` e `DraftGenerator` do
servidor MCP). O trace fica em `run/craftai/sessions/<id>/trace.jsonl` com argumentos completos e resultado de cada
chamada, inclusive dentro de `batch_execute` e através de reinícios. Validado de ponta a ponta: uma exploração da R1 do
triturador virou rascunho válido que passou em `scenario_run` na primeira execução.

Regras efetivamente aplicadas:
- **Arena:** bounding box das posições tocadas (exceto câmera de screenshot e comandos), margem de 1 bloco; o piso fica
  logo abaixo do bloco mais baixo (y = 0 do cenário).
- **Setup:** colocações de bloco antes da primeira ação de outro tipo.
- **Tempo:** `wait_ticks` e `time_control step/sprint` viram `wait N`; `wait_until` satisfeito vira `assert_eventually`
  com o mesmo limite; não satisfeito vira `wait` + nota. `unfreeze` gera aviso (tempo real não é reproduzível).
- **Asserções candidatas com o valor observado:** `inspect` (bloco + propriedades, cada slot, energia),
  `world_get_entities` (itens por id, ou "nenhuma entidade"), `world_get_blocks` (até 16 blocos), `check_conditions`
  (só as que passaram), e um `logs: {level: ERROR}` final.
- **`expect`:** inserções/extrações levam a quantidade movida observada.
- **Nada some em silêncio:** chamadas com erro, outras dimensões e condições que falharam viram `# NOTA:` no topo do arquivo.
- O YAML gerado é validado pelo compilador antes de ser entregue; nunca sobrescreve sem `overwrite: true`.

Pendente: `arena_capture` (.nbt, ADR-025), filtro de ações desfeitas, verificação automática em instância limpa.

## Regras do gravador (desenho original)
- Só ações de **escrita** viram passos; leituras viram **asserções candidatas** (por exemplo, um `inventory_read` que retornou "pó x2" sugere `assert inventory contains pó x2`).
- Esperas em tempo real viram `assert_eventually` com limite = ticks observados + margem (configurável, padrão 10%).
- Ações em mundos fora da região da arena geram aviso.
- O rascunho é salvo em `_drafts/` e **nunca** sobrescreve um cenário aprovado.
- O rascunho precisa passar numa instância limpa antes de ser proposto para aprovação (prova de reprodutibilidade).
