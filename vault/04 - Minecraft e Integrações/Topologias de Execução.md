---
tipo: integracao
status: aceito
tags: [craftai, tipo/integracao]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-005 Topologias e Estratégia de Instâncias]]", "[[Ciclo de Vida de Instâncias]]", "[[Modos de Uso (Exploratório x Regressão)]]"]
---

# Topologias de Execução

| Topologia | Processo | Pontes ativas | Uso | Fase |
|---|---|---|---|---|
| **Cliente + servidor integrado** | 1 (cliente) | Servidor + Cliente | Exploração, screenshot, GUI | F0/F1 |
| **Servidor dedicado headless** | 1 (servidor) | Servidor | Regressão local e CI | F2 |
| **Cliente headless + servidor integrado** | 1 (cliente via HeadlessMC/Xvfb) | Servidor + Cliente | Regressão com passos de cliente em CI | F3 |
| Cliente + servidor dedicado em rede | 2 | Ambas, em processos distintos | Bugs de rede/sync real | Pós-1.0 |

## Observações
- No servidor integrado, as duas pontes vivem no mesmo processo, mas em lados lógicos distintos; cada uma abre sua própria conexão com o MCP (lado `server` e lado `client`).
- O MCP roteia cada ferramenta para o lado correto (por exemplo, `client.screenshot` → ponte cliente).
