---
tipo: metricas
status: aceito
tags: [craftai, tipo/metricas]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[Escopo do MVP]]", "[[Requisitos Não Funcionais]]"]
---

# Métricas de Sucesso

## Metas de 3 meses (decisão D7)
1. **O agente valida sozinho:** o Claude Code implementa uma máquina no [[Mod de Exemplo]] e a valida no jogo **sem o desenvolvedor abrir o Minecraft**.
2. **Suíte de regressão:** o mod de exemplo tem testes automáticos rodando **em CI a cada commit**.

## Indicadores
| Indicador | Meta inicial | Como medir |
|---|---|---|
| Validações concluídas sem intervenção humana | ≥ 70% das features do mod de exemplo | Log de sessões |
| Tempo do pedido até a validação no jogo | < 5 min para uma máquina simples (hipótese a calibrar) | Timestamps da auditoria |
| Cenários de regressão gerados a partir da exploração | ≥ 1 por feature | Contagem no repositório |
| Taxa de testes flaky | < 1% (RNF-02) | 100 reexecuções da suíte — **medido em 2026-12-17: 0/1000** (mod de exemplo, local) |
| Duração da suíte em CI | < 5 min para 20 cenários | Tempo do job |
| Tempo da instalação até o primeiro teste | < 15 min (RNF-11) | Teste com usuário novo |
| Adoção externa (pós-MVP) | Primeiros usuários externos | Estrelas, issues, downloads |

> Os valores numéricos são **hipóteses** a calibrar depois das medições da F0/F1.
