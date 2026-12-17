---
tipo: autonomia
status: aceito
tags: [craftai, tipo/autonomia]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-014 CraftAI Não Altera Código-fonte]]", "[[Ciclo Agêntico e Responsabilidades]]"]
---

# Limites de Iteração e Escalonamento

## Regra
Limite **configurável**, padrão **3 falhas consecutivas na mesma asserção** ([[ADR-014 CraftAI Não Altera Código-fonte]]).

## Como funciona
- O [[Servidor MCP]] conta falhas por `(cenário, passo, asserção)` na sessão e informa no resumo: `Falhas consecutivas nesta asserção: 2/3`.
- Ao atingir o limite, o resumo inclui o aviso **"LIMITE ATINGIDO — escale ao desenvolvedor"** e um relatório de diagnóstico consolidado (o que foi tentado em cada iteração, com base no trace).
- A contagem zera quando a asserção passa.

## Limitação honesta
O CraftAI não controla o agente: o limite é **cumprido pelo agente** seguindo as skills. O CraftAI torna o limite visível e auditável, mas não consegue impedir uma 4ª tentativa. Opcionalmente (configuração), o CraftAI pode **recusar reexecuções** daquela asserção até um comando humano de liberação — avaliar na F2 se vale o atrito.

## Outros gatilhos de escalonamento (orientação das skills)
- Comportamento não coberto pela spec.
- Necessidade de alterar teste aprovado ou spec.
- Crash recorrente sem stacktrace no código do mod.
- Ambiente quebrado (build falha por motivo externo).
