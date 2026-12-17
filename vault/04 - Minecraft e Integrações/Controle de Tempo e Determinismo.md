---
tipo: integracao
status: aceito
tags: [craftai, tipo/integracao]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-011 Controle de Tempo Determinístico]]", "[[Registro de Riscos]]"]
---

# Controle de Tempo e Determinismo

Decisão em [[ADR-011 Controle de Tempo Determinístico]]. Esta nota lista as **fontes de não-determinismo** e a mitigação de cada uma (R-01).

| Fonte | Mitigação |
|---|---|
| TPS variável entre máquinas | Tempo congelado + `step N`; esperas sempre em ticks |
| Seed do mundo / aleatoriedade | Seed fixa por cenário; RNG do mundo controlado onde possível |
| Ciclo dia/noite, clima | `test_environment` com hora e clima fixos; `doDaylightCycle=false`, `doWeatherCycle=false` |
| Spawn de mobs | `doMobSpawning=false` no ambiente de teste |
| Chunks não carregados | Arena dentro da área do GameTest; espera explícita pelo carregamento |
| Ordem de tick de block entities | Testes não dependem da ordem entre máquinas independentes; documentar quando dependem |
| Threads de worldgen e IO | Mundo de teste plano (superflat/void) pré-gerado |
| Sincronização assíncrona com o cliente | Passos de cliente esperam confirmação de sincronização (eventual com limite) |
| Estado residual entre testes | Instância efêmera por execução de regressão ([[ADR-005 Topologias e Estratégia de Instâncias]]) |

## Primitivas de tempo
- `time.freeze()`, `time.unfreeze()`
- `time.step(n)`: avança exatamente n ticks e retorna o tick atual.
- `time.sprint(n)`: avança n ticks o mais rápido possível.
- `wait.until(condition, maxTicks)`: avança tick a tick até a condição, falhando ao atingir o limite.

## Spike necessário
Verificar como `/tick freeze` convive com o executor de GameTest (R-02). Se conflitar, usar o relógio do `GameTestHelper` na regressão e `/tick` só na exploração.
