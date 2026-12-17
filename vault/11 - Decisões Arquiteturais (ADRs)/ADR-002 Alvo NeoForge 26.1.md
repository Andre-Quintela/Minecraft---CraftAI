---
tipo: adr
id: ADR-002
status: aceito
decisoes_origem: [D2, D8]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Base Técnica NeoForge 26.1]]", "[[EP-21 Migração para 26.3]]"]
---

# ADR-002 — Alvo único: Minecraft/NeoForge 26.1.x

## Status
Aceito (2026-12-16). Revisada uma vez durante a entrevista: a primeira escolha ("1.21.x mais recente") partia de informação desatualizada.

## Contexto
- **Fato:** o Minecraft passou a numerar as versões por ano. NeoForge 26.1 exige Java 25 e Gradle 9.1+ ([NeoForge 26.1](https://neoforged.net/news/26.1release/)).
- **Fato:** a partir da 26.1 o jogo é distribuído **sem ofuscação** e com nomes de parâmetros ([Fabric docs](https://docs.fabricmc.net/develop/porting/mappings/)).
- **Fato:** o Minecraft 26.3 saiu em 15/09/2026 ([Fabric 26.3](https://fabricmc.net/2026/09/15/263.html)). O NeoForge para 26.3 aparecia como beta em fontes de terceiros na data da pesquisa.
- Suportar várias versões ou loaders multiplica o custo de manutenção, porque as APIs de GameTest, renderização e capabilities mudam entre versões.

## Decisão
O MVP suporta **apenas NeoForge, apenas a linha 26.1.x**. Multi-loader e multi-versão ficam fora do MVP. A migração para 26.3 é um épico da fase F4.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| 26.3.x | Mais recente | NeoForge em beta; APIs instáveis durante o MVP | Risco de retrabalho |
| 1.21.1 | Maior base de modpacks | Linha legada; ofuscada; GameTest antigo | Projeto nasceria desatualizado |
| Multi-loader (NeoForge + Fabric) | Público maior | Núcleo comum + adaptadores; custo dobrado | Fora do foco do MVP |

## Consequências
- Positivas: código sem ofuscação deixa stacktraces e introspecção legíveis para o agente; uma única superfície de API.
- Negativas: usuários em 1.21.1 não são atendidos; a 26.1 envelhece durante o desenvolvimento.
- A arquitetura deve **isolar o código dependente de versão** (adaptadores) para facilitar a migração ([[Registro de Riscos]] R-04).

## Rastreabilidade
- RNF-05 em [[Requisitos Não Funcionais]]
