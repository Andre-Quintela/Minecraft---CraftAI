---
tipo: componente
componente: gradle-plugin
linguagem: Java
fase_introducao: F0
status: aceito
tags: [craftai, tipo/componente, componente/gradle]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[ADR-017 Distribuição via Plugin Gradle e Skills]]", "[[ADR-006 Lançamento via Gradle do Projeto]]"]
---

# Plugin Gradle

## Responsabilidades
- Adicionar o mod `bridge` **somente** às run configurations de desenvolvimento e de teste (nunca à configuração de publicação).
- Criar runs dedicadas (`craftaiClient`, `craftaiServer`) com diretório `run/craftai/` e propriedades de sistema (token, callback).
- Tasks:
  - `craftaiTest`: executa a suíte de regressão headless (local e CI).
  - `craftaiServe`: inicia o servidor MCP (útil para depuração).
  - `craftaiMcpConfig`: gera a configuração do cliente MCP (por exemplo `.mcp.json`) apontando para o jar do servidor MCP.
  - `craftaiApprove`: atualiza o manifesto de aprovados (ação humana, [[Proteção de Testes Aprovados]]).
  - `craftaiInit`: prepara o projeto do mod para agentes (`.mcp.json`, skill, seção do `AGENTS.md`, modelo de spec, `_drafts/`), sem sobrescrever o que existe (`--force` sobrescreve). Implementado em 2026-12-17; ver `docs/instalacao.md`.
- Configurar o source set de teste com cenários e estruturas.

## Instalação desejada (RNF-11)
```kotlin
plugins {
    id("net.neoforged.moddev") version "..."
    id("dev.craftai") version "0.1.0"   // id definitivo depende do nome final
}
craftai {
    modId = "examplemod"
}
```
Depois: `./gradlew craftaiMcpConfig` e instalar as skills ([[Pacote de Skills para Agentes]]).

## Riscos
- Acoplamento às APIs do ModDevGradle (mudanças de versão).
