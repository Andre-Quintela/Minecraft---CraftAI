---
tipo: seguranca
status: aceito
tags: [craftai, tipo/seguranca]
criado: 2026-12-16
atualizado: 2026-12-17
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

**Implementado (2026-12-17):** o `craftaiReport` grava `build/craftai/runs/<run-id>/run.json` (MC, NeoForge, commit git,
seleção, repetição, propriedades JVM como bugs plantados, arquivos de cenário, falhas com mensagem) e copia os cenários
compilados usados, `report.html` e `junit.xml`. `./gradlew craftaiTest -Pcraftai.replay=<run-id>` reexecuta com essa
cópia e esses parâmetros sobre o código **atual** do mod (é o que se quer depois de uma correção), sem recompilar
cenários; o novo registro aponta `replayOf`. Ficam as 20 execuções mais recentes. Ainda não registrados: Java, SO,
hashes de estruturas e golden images.
