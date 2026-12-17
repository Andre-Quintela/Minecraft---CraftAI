# Usando o CraftAI num mod seu (outro repositório)

Requisitos: mod NeoForge **26.1.x** (o CraftAI é testado com MC 26.1.2 / NeoForge 26.1.2.130), ModDevGradle 2.x, JDK 25
para o Gradle do mod e `java` 21+ no PATH para o servidor MCP.

## 1. Instalar o CraftAI na máquina (uma vez, e de novo após atualizar o CraftAI)
No repositório do CraftAI:
```
./gradlew craftaiInstallLocal
```
Publica a ponte (`dev.craftai:craftai-bridge`) e o plugin Gradle (`dev.craftai`) no Maven local (`~/.m2`) e gera
`mcp-server/build/libs/craftai-mcp.jar`.

## 2. Configurar o projeto do mod
`settings.gradle`:
```groovy
pluginManagement {
    repositories {
        mavenLocal { content { includeGroup 'dev.craftai' } }
        gradlePluginPortal()
    }
}
```
`build.gradle`:
```groovy
plugins {
    id 'net.neoforged.moddev' version '2.0.150'
    id 'dev.craftai' version '0.1.0-SNAPSHOT'
}
```
O plugin cria as runs `craftaiServer`/`craftaiClient`/`craftaiGameTest` (diretório de jogo em `run/craftai/`) e injeta a
ponte **só** nelas: ela nunca entra no jar publicado do mod.

Se o `neoforge.mods.toml` do mod fixa a versão do Minecraft (ex.: `[26.1]`), use uma faixa como `[26.1,26.2)`.

## 3. Registrar o servidor MCP no agente
`.mcp.json` na raiz do mod (Claude Code):
```json
{
  "mcpServers": {
    "craftai": {
      "command": "java",
      "args": ["-jar", "<caminho do CraftAI>/mcp-server/build/libs/craftai-mcp.jar", "--project-dir", "."]
    }
  }
}
```
Em projeto multi-módulo, acrescente `"--module", ":nome-do-modulo"`.

## 4. Instruções para o agente
- Copie `skills/claude-code/craftai-validate-feature/` para `.claude/skills/` do mod (Claude Code).
- Para outros agentes, copie a seção "Usando o CraftAI para validar um mod" do `AGENTS.md` deste repositório.
- Crie `docs/features/` (specs com regras `- **R1 — Título:** ...`; arquivos `_*.md` são ignorados, servem de modelo) e
  `src/craftai/scenarios/_drafts/` (rascunhos de cenário).

## 5. Conferir
- No agente: `instance_start {type: "server"}` deve responder com `mods` contendo `craftai_bridge` e o seu mod.
- Regressão sem IA: `./gradlew craftaiTest` (relatório em `build/craftai/gametest/report.html`).
