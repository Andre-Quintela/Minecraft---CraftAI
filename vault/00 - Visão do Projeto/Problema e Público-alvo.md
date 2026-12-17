---
tipo: visao
status: aceito
tags: [craftai, tipo/visao]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Visão do Produto]]", "[[Métricas de Sucesso]]"]
---

# Problema e Público-alvo

## Problema
Com agentes de IA, implementar uma feature de mod ficou rápido; **validar continua manual**. O ciclo atual:

```mermaid
sequenceDiagram
    actor Dev as Desenvolvedor
    participant AI as Agente de IA
    participant MC as Minecraft
    Dev->>AI: Pede uma feature
    AI->>AI: Implementa
    Dev->>MC: Inicia o jogo, carrega o mundo (30–90 s)
    Dev->>MC: Monta o cenário e testa à mão
    Dev->>AI: Relata o problema
    Note over Dev,AI: Repete até funcionar
```

**Consequências observadas:**
- O desenvolvedor é o gargalo: o agente não fecha o ciclo sozinho.
- Nada do que foi testado fica registrado; a regressão não existe (o usuário não usa testes automatizados hoje, decisão D5).
- Bugs voltam silenciosamente em mudanças futuras.

**Natureza dos bugs (D3, D9):** metade de **lógica** (receitas, energia, inventários, progresso de máquinas) e metade **visual** (modelos, texturas, blockstates, render).

> Exemplos concretos de bugs reais não foram fornecidos na entrevista. O cenário de referência é a máquina de processamento do [[Mod de Exemplo]] (ver [[Casos de Uso]]).

## Público-alvo
| Persona | Descrição | Necessidade principal |
|---|---|---|
| **Modder com agente** (primária) | Desenvolve mods NeoForge com Claude Code ou similar | Que o agente valide sozinho e gere regressão |
| **Mantenedor de mod open source** | Recebe PRs e precisa evitar regressões | Suíte em CI que roda a cada PR |
| **Contribuidor do CraftAI** | Desenvolvedor Java da comunidade | Arquitetura clara, API de extensão |
| **Autor de mod integrável** | Quer que seus blocos sejam testáveis por terceiros | API de inspetores ([[Inspeção de Mods de Terceiros]]) |

Fora do público do MVP: autores de modpacks (KubeJS), usuários de Fabric/Forge, jogadores.
