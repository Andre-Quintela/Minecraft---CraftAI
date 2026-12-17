---
tipo: adr
id: ADR-005
status: aceito
decisoes_origem: [D6, D15]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Topologias de Execução]]", "[[Ciclo de Vida de Instâncias]]"]
---

# ADR-005 — Topologias suportadas e estratégia híbrida de instâncias

## Status
Aceito (2026-12-16)

## Contexto
Metade dos bugs do usuário é visual e exige cliente (D3); a regressão precisa rodar headless em CI. Abrir o jogo leva de 30 a 90 s (estimativa a medir), e o estado acumulado numa instância longa pode mascarar bugs.

## Decisão
- **Topologias do MVP:** (a) **cliente com servidor integrado** (singleplayer) para exploração, GUI e render; (b) **servidor dedicado headless** para regressão e CI.
- **Estratégia de instâncias híbrida:** uma instância **persistente** para exploração (hot-swap, `/reload`) e instâncias **limpas e efêmeras** para cada execução de regressão.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Só singleplayer | Um modo só | CI exigiria cliente headless sempre | Mais pesado e frágil em CI |
| Cliente + servidor dedicado em rede | Pega bugs reais de rede | Muito mais complexo | Adiado (ver [[Escopo do MVP]]) |
| Sempre instância limpa | Reprodutível | Ciclo lento na exploração | Atrapalha o fluxo exploratório |
| Sempre persistente | Rápido | Estado acumulado | Compromete reprodutibilidade |

## Consequências
- Bugs que só aparecem com servidor dedicado e cliente remoto ficam fora do MVP ([[Registro de Riscos]] R-07).
- Testes de cliente em CI (fase F3+) vão exigir cliente headless (HeadlessMC/Xvfb, ver [[CI e Execução Headless]]).
