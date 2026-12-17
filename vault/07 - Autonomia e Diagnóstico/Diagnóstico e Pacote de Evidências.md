---
tipo: autonomia
status: aceito
tags: [craftai, tipo/autonomia]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[Relatórios]]", "[[Persistência, Logs e Evidências]]", "[[Asserções Tipadas]]"]
---

# Diagnóstico e Pacote de Evidências

## Conteúdo do pacote de evidências (por falha)
| Item | Para que serve |
|---|---|
| Cenário, passo e asserção que falharam | Localização |
| Esperado × obtido, tick da falha | Natureza da diferença |
| Snapshot da arena no tick da falha (e no início) + diff | Estado do mundo |
| Estado detalhado dos alvos (capabilities, inspetor, NBT resumido) | Estado da máquina |
| Logs do intervalo do cenário (WARN+), exceções com stacktrace | Causa provável |
| Screenshot(s), quando houver ponte cliente | Evidência visual |
| Linha do tempo: passos executados por tick | Sequência |
| `run.json`: versões, seed, hashes, configuração | Reprodução |
| Contador de falhas consecutivas desta asserção | Escalonamento |

### Estado da implementação (2026-12-17)
Entregues: passo e asserção que falharam, esperado × obtido, tick; logs WARN+ do cenário com exceções; blocos não-ar
da arena com NBT resumido; entidades; estado do menu (passos `gui_*`); linha do tempo dos passos; `run.json` na
regressão; e, no `scenario_run` numa instância client, **screenshot da arena** logo após a falha (copiada para a pasta
do relatório e exibida no `report.html`; `screenshotOnFailure: false` desliga). Também entregue: `diagnosis` no relatório
(lista `{kind, message}` com as heurísticas abaixo: `exception`, `partial`, `setup`, `inert` e, se nada mais se aplica
a um `assert_eventually`, `timing`), mostrada no topo do cenário no `report.html` e no resumo do `scenario_run`. Ex.: com o
bug `single_output`, os 7 cenários que falham recebem "obtido 1 de 2 esperado(s) — falha parcial".

**Diff desde a última ação** (`evidence.changesSinceLastAction`): ao começar um passo passivo (`wait`, `assert*`,
`stable`, `screenshot`, `note`) logo após uma ação do cenário, a ponte guarda o estado da arena; numa falha durante a
espera/asserção, o relatório traz o que mudou desde então — blocos, chaves de NBT (antes → depois) e saldo de entidades —
ou seja, **só o que o mod fez sozinho**. Arena inalterada gera a pista `inert`. Ex.: com o bug `no_tick` (ticker não
registrado), 4 cenários recebem `inert` e as receitas mostram a energia do gerador chegando sem nenhum progresso.
**Falhas consecutivas**: o `craftaiReport` cruza a execução atual com as registradas em `build/craftai/runs/` (cada
`run.json` guarda `results.failures` e `results.passed`) e marca cada cenário que falhou com `failStreak`/`failingSince`
("Falha há N execuções seguidas (desde <runId>)" no `report.html` e aviso no log do Gradle). Execuções que não rodaram o
cenário (filtro `-Pcraftai.tests`) são puladas; o contador para na última em que ele passou.

## Heurísticas que o CraftAI pré-computa (determinísticas)
- Exceção lançada durante o cenário → destacada no topo.
- Valor "quase certo" (por exemplo, 1 de 2 itens) → indicado como falha parcial.
- Bloco alvo ausente ou trocado → indicado como problema de setup, não de lógica.
- Nada mudou na arena desde a última ação do cenário → o mod não reagiu (`inert`).
- Cenário aprovado modificado → destacado antes de tudo.

## Responsabilidade do agente
Formular hipóteses a partir das evidências, separando **fato observado**, **hipótese** e **sugestão** ([[Pacote de Skills para Agentes]]).
