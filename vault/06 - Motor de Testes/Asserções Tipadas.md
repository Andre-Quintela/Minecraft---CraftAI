---
tipo: testes
status: proposto
tags: [craftai, tipo/testes]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[ADR-013 IA Não Reprova Regressão]]", "[[Modelo de Cenário]]", "[[EP-11 Asserções Tipadas]]"]
---

# Asserções Tipadas

Somente estas asserções podem reprovar regressão ([[ADR-013 IA Não Reprova Regressão]]).

| Família | Exemplos | Fase |
|---|---|---|
| **Bloco** | bloco em pos é X; propriedade de blockstate = valor; bloco ausente | F2 |
| **Block entity** | campo de inspetor (`progress == 0`); NBT path (com aviso de fragilidade) | F2 |
| **Inventário** | contém item/quantidade; slot vazio; total de itens; componentes de item | F2 |
| **Energia / fluido** | igual, maior, menor, entre; fluido e quantidade | F2 |
| **Entidade** | existe/não existe tipo X na região; contagem; dados | F2 |
| **Logs e exceções** | nenhum ERROR; nenhuma exceção; mensagem com regex aparece | F2 |
| **Temporais** | `eventually` (até N ticks); `never` (durante N ticks); `stable` (inalterado por N ticks) | F2 |
| **Cliente / GUI** | slot exibido contém X; dado do menu exibido = valor do servidor | F3 |
| **Visual** | similaridade com golden image ≥ limiar, em cena de captura | F4 |

## Estado (2026-12-16)
Todas as famílias de F2 implementadas em `Conditions` (ponte), com a mesma forma em `check_conditions`, `wait_until` e
cenários: `block`, `inventory`, `energy`, `fluid` (mB), `entities`, `nbt` (caminho `a.b[0].c`), `logs`, `gui` e `inspector` (campo nomeado registrado pelo mod, `field: a.b`, igualdade com número/texto/booleano ou faixa numérica); temporais
`assert_eventually`, `assert_never` e `stable`. Desde 2026-12-17 também `gui` (menu aberto por `gui_open`):
`{gui: {open?, type?, slot? | carried: true | data: i, item?, empty?, N}}` — a parte de servidor da família
"Cliente / GUI" de F3 (o valor exibido na tela do cliente continua pendente). "Campo de inspetor" fica para a API de inspetores (F4).

## Resultado de uma asserção
```json
{ "assertion": "inventory.contains", "target": [2,1,1], "expected": {"item":"examplemod:iron_dust","count":2},
  "actual": {"item":"examplemod:iron_dust","count":1}, "tick": 220, "passed": false,
  "evidence": ["evidence/step-3/snapshot.json", "evidence/step-3/log.txt"] }
```
Esperado × obtido sempre presentes, para o diagnóstico ([[Diagnóstico e Pacote de Evidências]]).
