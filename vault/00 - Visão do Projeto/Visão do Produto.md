---
tipo: visao
status: aceito
tags: [craftai, tipo/visao]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Problema e Público-alvo]]", "[[Posicionamento e Diferenciais]]", "[[Escopo do MVP]]"]
---

# Visão do Produto

> **CraftAI** (codinome provisório) é um **framework open source de QA automatizado para mods NeoForge**, que permite a agentes de IA explorar uma instância real do Minecraft e transformar o que validaram em **testes de regressão determinísticos**, executáveis sem IA, inclusive em CI.

## Declaração de visão
Para **desenvolvedores de mods NeoForge que usam agentes de IA**, que hoje precisam abrir o jogo e testar manualmente cada mudança, o CraftAI é um **framework de QA** que fecha o ciclo de validação dentro do fluxo do agente. Diferente dos MCPs de Minecraft existentes, que só expõem controle do jogo, o CraftAI produz **testes de regressão reutilizáveis, evidências diagnósticas e rastreabilidade até a especificação**.

## O que o produto é
- Um **mod-ponte** (servidor e cliente) que expõe o jogo de forma segura e determinística.
- Um **servidor MCP externo** que gerencia instâncias e oferece ferramentas ao agente ([[ADR-004 Servidor MCP Externo em Java|ADR-004]]).
- Um **motor de testes** sobre o GameTest nativo ([[ADR-012 Cenários Declarativos sobre GameTest Nativo|ADR-012]]).
- Um **plugin Gradle** e um **pacote de skills** para o agente ([[ADR-017 Distribuição via Plugin Gradle e Skills|ADR-017]]).

## O que o produto não é
- Não é um bot que "joga" Minecraft nem um agente autônomo de gameplay.
- Não é um editor de código: quem corrige é o agente ([[ADR-014 CraftAI Não Altera Código-fonte|ADR-014]]).
- Não é um substituto de testes unitários (JUnit) para lógica pura.

## Ciclo que o produto habilita
```mermaid
flowchart LR
    P[Planejar<br/>agente] --> E[Executar<br/>CraftAI]
    E --> O[Observar<br/>CraftAI]
    O --> V[Validar<br/>CraftAI]
    V -->|passou| G[Gravar como regressão]
    V -->|falhou| D[Diagnosticar<br/>agente + evidências]
    D --> C[Corrigir<br/>agente]
    C --> R[Reexecutar<br/>CraftAI]
    R --> V
```
Detalhes em [[Ciclo Agêntico e Responsabilidades]].

## Princípios de produto
1. **Determinismo onde importa:** regressão nunca depende de IA ([[ADR-013 IA Não Reprova Regressão|ADR-013]]).
2. **Evidência antes de opinião:** toda falha vem com pacote de evidências.
3. **O agente é o usuário principal**, o humano é o aprovador.
4. **Seguro por padrão:** isolamento e auditoria ([[ADR-019 Isolamento e Segurança da Ponte|ADR-019]]).
5. **Ecossistema nativo:** usar GameTest, Gradle e capabilities do NeoForge em vez de reinventar.
