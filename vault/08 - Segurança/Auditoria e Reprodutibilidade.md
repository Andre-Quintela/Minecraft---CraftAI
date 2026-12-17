---
tipo: seguranca
status: aceito
tags: [craftai, tipo/seguranca]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-019 Isolamento e Segurança da Ponte]]", "[[Persistência, Logs e Evidências]]"]
---

# Auditoria e Reprodutibilidade

## Registro de auditoria (`run/craftai/audit/*.jsonl`)
```json
{"ts":"2026-12-20T14:01:12.331Z","session":"s-9f2","instance":"persistent-client","tick":48213,
 "tool":"world_set_blocks","args":{"count":3},"result":"ok","duration_ms":41}
```
Campos obrigatórios: horário, sessão, instância, tick, ferramenta, parâmetros (resumidos se grandes), resultado, duração (RNF-06).

## Reprodutibilidade de uma execução (`run.json`)
- Versões: MC, NeoForge, Java, CraftAI, mod em teste (commit git).
- Seed, ambiente, regras de jogo.
- Hash de cada cenário, estrutura e golden image usados.
- Configuração efetiva do CraftAI.
- Sistema operacional e topologia.

Meta: qualquer falha pode ser reexecutada com `craftaiTest --replay <run-id>` (RNF-12).
