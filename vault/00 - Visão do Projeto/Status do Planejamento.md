---
tipo: status
status: vivo
tags: [craftai, tipo/status]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[Índice de ADRs]]", "[[Registro de Riscos]]"]
---

# Status do Planejamento

Nota viva: registra o estado das decisões, das dúvidas em aberto e dos critérios de conclusão do planejamento. **A fonte da verdade de cada decisão é o ADR correspondente.**

## Decisões da entrevista (D-x → ADR)
| D | Resumo | Onde está |
|---|---|---|
| D1, D31 | Open source, MIT | [[ADR-001 Open Source com Licença MIT]] |
| D2, D8 | NeoForge 26.1.x apenas | [[ADR-002 Alvo NeoForge 26.1]] |
| D3, D9 | Bugs meio a meio lógica/visual; prioridade lógica de máquina + render | [[Problema e Público-alvo]] |
| D4 | Exploratório + regressão gerada | [[ADR-003 Modos Exploratório e Regressão]] |
| D5 | Usuário não usa testes hoje | [[Problema e Público-alvo]] |
| D6, D15 | Instâncias híbridas; singleplayer + dedicado headless | [[ADR-005 Topologias e Estratégia de Instâncias]] |
| D7 | Sucesso = agente valida sozinho + suíte em CI | [[Métricas de Sucesso]] |
| D10 | Jogador por camadas | [[ADR-007 Jogador Simulado por Camadas]] |
| D11 | Lançamento via Gradle | [[ADR-006 Lançamento via Gradle do Projeto]] |
| D12 | Visual combinado por modo | [[ADR-009 Validação Visual Combinada por Modo]] |
| D13 | GUI semântica | [[ADR-008 Interação Semântica com GUIs]] |
| D14, D16 | MCP externo em Java | [[ADR-004 Servidor MCP Externo em Java]] |
| D17, D18 | Primitivas + cenários; comandos só em mundo de teste | [[ADR-010 Granularidade de Ferramentas e Comandos]] |
| D19 | Controle de tempo | [[ADR-011 Controle de Tempo Determinístico]] |
| D20, D22, D23 | Cenários declarativos sobre GameTest | [[ADR-012 Cenários Declarativos sobre GameTest Nativo]] |
| D21 | IA não reprova regressão | [[ADR-013 IA Não Reprova Regressão]] |
| D24, D27 | CraftAI não altera código; limite de 3 iterações | [[ADR-014 CraftAI Não Altera Código-fonte]] |
| D25 | Testes aprovados travados | [[ADR-015 Trava de Testes Aprovados]] |
| D26 | Specs de feature | [[ADR-016 Specs de Feature como Fonte da Verdade]] |
| D28, D29 | Plugin Gradle + skills | [[ADR-017 Distribuição via Plugin Gradle e Skills]] |
| D30 | Relatórios | [[ADR-018 Formatos de Relatório]] |
| D32 | Isolamento | [[ADR-019 Isolamento e Segurança da Ponte]] |
| D33 | Do zero, foco em QA | [[ADR-020 Construção do Zero com Foco em QA]] |
| D34 | Mod de exemplo como piloto | [[ADR-021 Mod de Exemplo como Piloto]] |
| D35 | Nome provisório | (pendente abaixo) |
| D36 | Screenshot já em F1 | [[ADR-022 Screenshot Antecipada no Roadmap]] |
| D37–D39 | Vault em pt-BR, em `vault/`; backlog com histórias em F0–F2 | Este Vault |
| D40 | Protocolo da ponte: JSON-RPC 2.0 sobre WebSocket localhost | [[ADR-023 Protocolo JSON-RPC sobre WebSocket]] |
| D41 | Cenários em YAML com JSON Schema | [[ADR-024 Cenários em YAML com JSON Schema]] |
| D42 | Captura de arena mista (passos ou .nbt) | [[ADR-025 Captura de Arena a partir da Exploração]] |

## Decisões pendentes
- [x] Protocolo da ponte → [[ADR-023 Protocolo JSON-RPC sobre WebSocket]] (aceito em 2026-12-16)
- [x] Formato dos cenários → [[ADR-024 Cenários em YAML com JSON Schema]] (aceito em 2026-12-16)
- [x] Captura de arena → [[ADR-025 Captura de Arena a partir da Exploração]] (aceito em 2026-12-16)
- [x] Inspetores por IMC sem dependência → [[ADR-026 Inspetores por IMC sem Dependência]] (aceito em 2026-12-17)
- [ ] Nome final do produto, com checagem de conflitos em Modrinth, CurseForge e GitHub (F4)
- [ ] Qual mod de terceiros usar na validação antes da 1.0 (R-10) — candidato: MysticRealm, do usuário (já configurado com o CraftAI em 2026-12-17)

## Dúvidas em aberto
- [ ] Exemplos reais de bugs do usuário (não fornecidos; enriqueceriam [[Casos de Uso]]).
- [x] Tempos reais de inicialização via Gradle em 26.1 — servidor dedicado pronto em ~13 s com o build em cache (`instance_start`, medido em 2026-12-17); a regressão completa (`craftaiTest`, 11 testes) leva ~40 s de ponta a ponta.
- [x] Interação de `/tick freeze` com o executor de GameTest — não há conflito: o tick do cenário acompanha o `gameTime` (idempotente por tick); ao vivo, com o jogo congelado, o runner avança por step exato; no servidor de GameTest o tempo corre normal. Ver [[Modelo de Cenário]].
- [x] Schema exato de `test_instance`/`test_environment` na 26.1 — resolvido com tipo próprio `craftai:scenario` registrado em código, sem datapack. Ver [[Integração com GameTest Nativo]].
- [x] Como passar screenshots ao agente com menor custo de tokens — os dois: `screenshot` grava o PNG em `run/craftai/evidence/screenshots/` e devolve inline por padrão (`inline: false` só devolve o caminho).
- [x] Biblioteca WebSocket dentro do jogo — `java.net.http.WebSocket` do JDK (cliente, no jogo), sem dependência extra; o servidor MCP usa Java-WebSocket.

## Critérios de conclusão do planejamento
- [x] Visão de produto aprovada → [[Visão do Produto]]
- [x] Problema e público-alvo → [[Problema e Público-alvo]]
- [x] Escopo inicial e funcionalidades priorizadas → [[Escopo do MVP]]
- [x] Requisitos funcionais e não funcionais → [[MOC Requisitos]]
- [x] Arquitetura de alto nível → [[Visão Geral da Arquitetura]]
- [x] Componentes e responsabilidades → pasta Componentes
- [x] Estratégia de integração com Minecraft → [[Base Técnica NeoForge 26.1]]
- [x] Estratégia de comunicação MCP → [[Catálogo de Ferramentas MCP]], [[Protocolo da Ponte]]
- [x] Estratégia de testes e validação → [[Modelo de Cenário]], [[Regressão e CI]]
- [x] Estratégia de autonomia e segurança → [[Ciclo Agêntico e Responsabilidades]], [[Modelo de Ameaças]]
- [x] Riscos e limitações → [[Registro de Riscos]]
- [x] Roadmap por fases → [[Roadmap]]
- [x] Backlog inicial priorizado → [[Backlog (MOC)]]
- [x] Decisões arquiteturais registradas → [[Índice de ADRs]]
- [x] Referências técnicas → [[Panorama de Soluções Existentes]]
- [x] **Revisão final do Vault pelo usuário**
