# Usando o CraftAI num mod seu (outro repositório)

Requisitos: mod NeoForge **26.1.x** (o CraftAI é testado com MC 26.1.2 / NeoForge 26.1.2.130), ModDevGradle 2.x, JDK 25
para o Gradle do mod e `java` 21+ no PATH para o servidor MCP.

## 1. Instalar o CraftAI na máquina (uma vez, e de novo após atualizar o CraftAI)
No repositório do CraftAI:
```
./gradlew craftaiInstallLocal
```
Publica a ponte (`dev.craftai:craftai-bridge`) e o plugin Gradle (`dev.craftai`) no Maven local (`~/.m2`) e copia o
servidor MCP para `~/.craftai/craftai-mcp.jar`.

## 2. Aplicar o plugin no projeto do mod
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

## 3. Preparar o projeto para o agente
```
./gradlew craftaiInit
```
Cria o que falta, sem sobrescrever o que existe (`--force` sobrescreve):
- `.mcp.json` com o servidor `craftai` (mescla com outros servidores; em multi-módulo, já inclui `--module`);
- `.claude/skills/craftai-validate-feature/SKILL.md` (Claude Code);
- a seção do CraftAI no `AGENTS.md` (outros agentes), entre `<!-- craftai:begin -->` e `<!-- craftai:end -->`;
- `docs/features/_TEMPLATE.md` (modelo de spec; arquivos `_*.md` são ignorados na cobertura) e
  `src/craftai/scenarios/_drafts/`.

O `.mcp.json` aponta para `~/.craftai/craftai-mcp.jar` por caminho absoluto (outro local: `-Pcraftai.mcpJar=<caminho>`).

## 4. Conferir
- Abra o agente na pasta do mod e aprove o servidor MCP `craftai`.
- `instance_start {type: "server"}` deve responder com `mods` contendo `craftai_bridge` e o seu mod.
- Regressão sem IA: `./gradlew craftaiTest` (relatório em `build/craftai/gametest/report.html`).

## Opcional: inspetores
Para o agente ver o estado do mod por nome (`status`, `progress`...) em vez de NBT cru, registre um inspetor por IMC,
sem depender do CraftAI: [inspetores.md](inspetores.md).
