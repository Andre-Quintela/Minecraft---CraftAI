---
tipo: autonomia
status: aceito
tags: [craftai, tipo/autonomia]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-014 CraftAI Não Altera Código-fonte]]", "[[Pacote de Skills para Agentes]]", "[[Limites de Iteração e Escalonamento]]"]
---

# Ciclo Agêntico e Responsabilidades

Decisão em [[ADR-014 CraftAI Não Altera Código-fonte]].

| Etapa | Responsável | Natureza | Entrada | Saída |
|---|---|---|---|---|
| Planejar | Agente (guiado pelas skills) | IA | Spec, pedido do usuário | Plano de verificação |
| Executar | CraftAI | Determinístico | Ferramentas / cenário | Estado do jogo alterado |
| Observar | CraftAI | Determinístico | Inspeção, logs, screenshots | Observações + evidências |
| Validar | CraftAI | Determinístico | Asserções tipadas | Passou / falhou com esperado × obtido |
| Diagnosticar | Agente | IA | Pacote de evidências | Hipóteses |
| Corrigir | Agente | IA | Hipótese | Mudança de código (sob as permissões do agente) |
| Reexecutar | CraftAI (disparado pelo agente) | Determinístico | Mesmo cenário | Novo resultado |
| Proteger a regressão | CraftAI + humano | Determinístico + aprovação | Manifesto | Aprovação ou bloqueio |

## Níveis de autonomia
| Nível | O agente pode | Exige humano |
|---|---|---|
| Explorar | Usar ferramentas em mundo de teste | — |
| Criar testes | Gerar e executar rascunhos | Aprovar para virar regressão |
| Corrigir código | Editar o mod (permissões do próprio agente) | Revisão do PR |
| Alterar teste aprovado | Propor alteração | **Sempre** ([[ADR-015 Trava de Testes Aprovados]]) |
| Alterar spec | Propor alteração | Revisão (spec define intenção) |

## Distinguindo bug de intenção
O agente compara o observado com a **spec** ([[Specs de Feature]]). Sem regra na spec cobrindo o comportamento, o agente **não corrige**: registra como "comportamento não especificado" e pergunta ao humano.
