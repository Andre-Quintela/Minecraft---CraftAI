---
tipo: moc
status: vivo
tags: [craftai, tipo/moc]
criado: 2026-12-16
atualizado: 2026-12-16
---

# CraftAI — Home

> Framework open source de QA automatizado para mods NeoForge: o agente explora o jogo via MCP e transforma o que validou em testes de regressão determinísticos. Codinome provisório.

**Estado:** planejamento concluído e revisado pelo usuário (2026-12-16); próxima etapa: F0 — Fundação → [[Status do Planejamento]] · [[Roadmap]]

## Comece por aqui
1. [[Visão do Produto]]
2. [[Problema e Público-alvo]]
3. [[Posicionamento e Diferenciais]]
4. [[Visão Geral da Arquitetura]]
5. [[Roadmap]]

## Mapa do Vault
| Área | Notas principais |
|---|---|
| 00 Visão | [[Visão do Produto]] · [[Problema e Público-alvo]] · [[Status do Planejamento]] · [[Registro de Riscos]] |
| 01 Produto | [[Posicionamento e Diferenciais]] · [[Escopo do MVP]] · [[Métricas de Sucesso]] · [[Modos de Uso (Exploratório x Regressão)]] |
| 02 Requisitos | [[MOC Requisitos]] · [[Casos de Uso]] · [[Requisitos Funcionais]] · [[Requisitos Não Funcionais]] |
| 03 Arquitetura | [[Visão Geral da Arquitetura]] · [[Protocolo da Ponte]] · [[Ciclo de Vida de Instâncias]] · [[Fluxos de Execução]] · [[Persistência, Logs e Evidências]] |
| 03 Componentes | [[Servidor MCP]] · [[Ponte Servidor]] · [[Ponte Cliente]] · [[Runner de Cenários]] · [[Plugin Gradle]] · [[Mod de Exemplo]] |
| 04 Minecraft | [[Base Técnica NeoForge 26.1]] · [[Jogador Simulado]] · [[Inspeção de Mods de Terceiros]] · [[GUIs e Menus]] · [[Controle de Tempo e Determinismo]] · [[Topologias de Execução]] |
| 05 MCP e Agentes | [[Catálogo de Ferramentas MCP]] · [[Resources MCP]] · [[Descoberta e Ferramentas Dinâmicas]] · [[Sessões, Erros e Timeouts]] · [[Pacote de Skills para Agentes]] |
| 06 Testes | [[Modelo de Cenário]] · [[Asserções Tipadas]] · [[Arenas e Structure Templates]] · [[Integração com GameTest Nativo]] · [[Da Exploração ao Teste]] · [[Regressão e CI]] · [[Validação Visual]] · [[Relatórios]] |
| 07 Autonomia | [[Ciclo Agêntico e Responsabilidades]] · [[Specs de Feature]] · [[Diagnóstico e Pacote de Evidências]] · [[Limites de Iteração e Escalonamento]] |
| 08 Segurança | [[Modelo de Ameaças]] · [[Isolamento de Mundos]] · [[Proteção de Testes Aprovados]] · [[Auditoria e Reprodutibilidade]] |
| 09 Roadmap | [[Roadmap]] |
| 10 Backlog | [[Backlog (MOC)]] |
| 11 ADRs | [[Índice de ADRs]] |
| 12 Pesquisa | [[Panorama de Soluções Existentes]] · [[MCPs para Minecraft]] · [[GameTest e Testframeworks]] · [[CI e Execução Headless]] · [[Agentes de IA em Jogos]] · [[Fontes]] |
| 13 Glossário | [[Glossário]] |
| Templates | [[Template ADR]] · [[Template Requisito]] · [[Template Épico]] · [[Template História]] · [[Template Componente]] · [[Template Referência]] · [[Template Spec de Feature]] |

## Convenções do Vault
- **Frontmatter** em toda nota: `tipo`, `status` (`rascunho` | `proposto` | `aceito` | `vivo` | `obsoleto`), `tags`, datas, `relacionados`.
- **Tags:** `tipo/*`, `fase/f0`–`fase/f4`, `componente/*`, `status/*`.
- **Fonte da verdade:** decisões nos ADRs; requisitos nas tabelas RF/RNF; riscos no [[Registro de Riscos]]. Outras notas **linkam**, não repetem.
- **Fato × hipótese:** afirmações técnicas não verificadas são marcadas como **Hipótese**; fatos trazem fonte.
- **IDs estáveis:** D-x (decisões da entrevista), ADR-xxx, RF-xx, RNF-xx, UC-xx, EP-xx, HS-xx.y, R-xx, T-x.
