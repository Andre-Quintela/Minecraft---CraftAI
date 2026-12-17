---
tipo: requisitos
categoria: funcional
status: aceito
tags: [craftai, tipo/requisito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[MOC Requisitos]]", "[[Requisitos Não Funcionais]]", "[[Backlog (MOC)]]"]
---

# Requisitos Funcionais

Prioridade MoSCoW: **M** = must, **S** = should, **C** = could. Fase conforme o [[Roadmap]].

## Instâncias e ciclo de vida
| ID | Requisito | Prior. | Fase | Origem | Épico |
|---|---|---|---|---|---|
| RF-01 | Iniciar uma instância (cliente com servidor integrado, ou servidor dedicado headless) usando as tasks Gradle do projeto | M | F0 | [[ADR-006 Lançamento via Gradle do Projeto\|ADR-006]] | [[EP-03 Ciclo de Vida de Instâncias\|EP-03]] |
| RF-02 | Encerrar e reiniciar uma instância, inclusive à força em caso de travamento | M | F0 | [[ADR-005 Topologias e Estratégia de Instâncias\|ADR-005]] | [[EP-03 Ciclo de Vida de Instâncias\|EP-03]] |
| RF-03 | Reconectar automaticamente à ponte após reinício, mantendo a sessão MCP | M | F0 | [[ADR-004 Servidor MCP Externo em Java\|ADR-004]] | [[EP-03 Ciclo de Vida de Instâncias\|EP-03]] |
| RF-04 | Informar estado da instância (iniciando, pronta, mundo carregado, travada, encerrada) e motivo de crash | M | F0 | [[Ciclo de Vida de Instâncias]] | [[EP-03 Ciclo de Vida de Instâncias\|EP-03]] |
| RF-05 | Aplicar hot-swap/`/reload` na instância persistente e informar quando é necessário reiniciar | S | F1 | [[ADR-005 Topologias e Estratégia de Instâncias\|ADR-005]] | [[EP-03 Ciclo de Vida de Instâncias\|EP-03]] |

## Descoberta
| ID | Requisito | Prior. | Fase | Origem | Épico |
|---|---|---|---|---|---|
| RF-06 | Informar versão do Minecraft, NeoForge, Java e lista de mods carregados | M | F1 | [[Resources MCP]] | [[EP-05 Primitivas de Mundo e Inspeção\|EP-05]] |
| RF-07 | Expor registros (blocos, itens, entidades, receitas, tipos de menu) como Resources consultáveis e paginados | M | F1 | [[Resources MCP]] | [[EP-05 Primitivas de Mundo e Inspeção\|EP-05]] |
| RF-08 | Expor ferramentas e inspetores registrados por extensões | C | F4 | [[Descoberta e Ferramentas Dinâmicas]] | [[EP-19 API Pública de Inspetores\|EP-19]] |

## Mundo e inspeção
| ID | Requisito | Prior. | Fase | Origem | Épico |
|---|---|---|---|---|---|
| RF-09 | Consultar bloco, blockstate e dados do block entity numa posição ou região | M | F1 | UC-01 | [[EP-05 Primitivas de Mundo e Inspeção\|EP-05]] |
| RF-10 | Colocar, remover e preencher blocos (com blockstate e NBT) | M | F1 | UC-01 | [[EP-05 Primitivas de Mundo e Inspeção\|EP-05]] |
| RF-11 | Consultar entidades por região e tipo, com dados relevantes | M | F1 | UC-01 | [[EP-05 Primitivas de Mundo e Inspeção\|EP-05]] |
| RF-12 | Ler inventários, energia e fluidos via capabilities do NeoForge, por lado | M | F1 | [[Inspeção de Mods de Terceiros]] | [[EP-05 Primitivas de Mundo e Inspeção\|EP-05]] |
| RF-13 | Inserir e extrair itens, energia e fluidos via capabilities | M | F1 | UC-01 | [[EP-05 Primitivas de Mundo e Inspeção\|EP-05]] |
| RF-14 | Executar comandos de jogo arbitrários **apenas em mundos de teste** | S | F1 | [[ADR-010 Granularidade de Ferramentas e Comandos\|ADR-010]] | [[EP-05 Primitivas de Mundo e Inspeção\|EP-05]] |
| RF-15 | Executar um lote de ações numa única chamada, com resultado por ação | M | F1 | [[ADR-010 Granularidade de Ferramentas e Comandos\|ADR-010]] | [[EP-05 Primitivas de Mundo e Inspeção\|EP-05]] |

## Jogador e tempo
| ID | Requisito | Prior. | Fase | Origem | Épico |
|---|---|---|---|---|---|
| RF-16 | FakePlayer: usar item, interagir com bloco/entidade, colocar/quebrar como jogador | M | F1 | [[ADR-007 Jogador Simulado por Camadas\|ADR-007]] | [[EP-06 Jogador Simulado e Controle de Tempo\|EP-06]] |
| RF-17 | Jogador do cliente: teleportar, olhar para um ponto, interagir | S | F1 | [[ADR-007 Jogador Simulado por Camadas\|ADR-007]] | [[EP-07 Ponte Cliente Mínima e Screenshot\|EP-07]] |
| RF-18 | Abrir a GUI de um bloco e operar o menu semanticamente (slots, botões, dados sincronizados) | M | F3 | [[ADR-008 Interação Semântica com GUIs\|ADR-008]] | [[EP-15 GUI Semântica\|EP-15]] |
| RF-19 | Congelar, avançar N ticks e acelerar o tempo | M | F1 | [[ADR-011 Controle de Tempo Determinístico\|ADR-011]] | [[EP-06 Jogador Simulado e Controle de Tempo\|EP-06]] |
| RF-20 | Aguardar uma condição com limite máximo de ticks | M | F1 | [[ADR-011 Controle de Tempo Determinístico\|ADR-011]] | [[EP-06 Jogador Simulado e Controle de Tempo\|EP-06]] |

## Observação e evidências
| ID | Requisito | Prior. | Fase | Origem | Épico |
|---|---|---|---|---|---|
| RF-21 | Consultar logs do jogo filtrados (nível, logger, regex, intervalo) | M | F1 | UC-04 | [[EP-08 Observabilidade e Resumo para o Agente\|EP-08]] |
| RF-22 | Assinar eventos do jogo (exceções, mudanças de bloco numa região, mensagens) | S | F1 | UC-04 | [[EP-08 Observabilidade e Resumo para o Agente\|EP-08]] |
| RF-23 | Capturar screenshot com câmera posicionada (posição, direção, FOV) | M | F1 | [[ADR-022 Screenshot Antecipada no Roadmap\|ADR-022]] | [[EP-07 Ponte Cliente Mínima e Screenshot\|EP-07]] |
| RF-24 | Capturar snapshot de estado de uma região (blocos, block entities, entidades) para diff | S | F1 | [[Diagnóstico e Pacote de Evidências]] | [[EP-08 Observabilidade e Resumo para o Agente\|EP-08]] |
| RF-25 | Montar o pacote de evidências de uma falha | M | F2 | [[Diagnóstico e Pacote de Evidências]] | [[EP-14 Regressão em CI e JUnit\|EP-14]] |

## Testes
| ID | Requisito | Prior. | Fase | Origem | Épico |
|---|---|---|---|---|---|
| RF-26 | Executar um cenário declarativo, local ou headless, e retornar resultado por passo | M | F2 | [[ADR-012 Cenários Declarativos sobre GameTest Nativo\|ADR-012]] | [[EP-10 Formato de Cenário e Intérprete GameTest\|EP-10]] |
| RF-27 | Validar o cenário contra o schema antes de executar | M | F2 | [[ADR-024 Cenários em YAML com JSON Schema\|ADR-024]] | [[EP-10 Formato de Cenário e Intérprete GameTest\|EP-10]] |
| RF-28 | Avaliar asserções tipadas (blocos, inventários, energia, entidades, logs, eventual em N ticks) | M | F2 | [[Asserções Tipadas]] | [[EP-11 Asserções Tipadas\|EP-11]] |
| RF-29 | Gravar a sessão exploratória e gerar um rascunho de cenário | M | F2 | [[ADR-003 Modos Exploratório e Regressão\|ADR-003]] | [[EP-12 Da Exploração ao Teste\|EP-12]] |
| RF-30 | Capturar uma região como structure template e referenciá-la no cenário | M | F2 | [[ADR-025 Captura de Arena a partir da Exploração\|ADR-025]] | [[EP-12 Da Exploração ao Teste\|EP-12]] |
| RF-31 | Manter manifesto de cenários aprovados e detectar alterações | M | F2 | [[ADR-015 Trava de Testes Aprovados\|ADR-015]] | [[EP-13 Testes Aprovados e Specs de Feature\|EP-13]] |
| RF-32 | Vincular cenários a regras de specs de feature e reportar cobertura | S | F2 | [[ADR-016 Specs de Feature como Fonte da Verdade\|ADR-016]] | [[EP-13 Testes Aprovados e Specs de Feature\|EP-13]] |
| RF-33 | Executar a suíte de regressão headless via task Gradle (local e CI) | M | F2 | [[Regressão e CI]] | [[EP-14 Regressão em CI e JUnit\|EP-14]] |
| RF-34 | Comparar screenshot com golden image em cena de captura padronizada | C | F4 | [[ADR-009 Validação Visual Combinada por Modo\|ADR-009]] | [[EP-18 Golden Images\|EP-18]] |

## Relatórios
| ID | Requisito | Prior. | Fase | Origem | Épico |
|---|---|---|---|---|---|
| RF-35 | Gerar resumo compacto para o agente com referências a evidências | M | F1 | [[ADR-018 Formatos de Relatório\|ADR-018]] | [[EP-08 Observabilidade e Resumo para o Agente\|EP-08]] |
| RF-36 | Gerar JUnit XML | M | F2 | [[ADR-018 Formatos de Relatório\|ADR-018]] | [[EP-14 Regressão em CI e JUnit\|EP-14]] |
| RF-37 | Gerar relatório HTML estático por execução | S | F3 | [[ADR-018 Formatos de Relatório\|ADR-018]] | [[EP-16 Relatório HTML\|EP-16]] |

## Segurança e extensão
| ID | Requisito | Prior. | Fase | Origem | Épico |
|---|---|---|---|---|---|
| RF-38 | Registrar toda ação do agente em log de auditoria | M | F1 | [[ADR-019 Isolamento e Segurança da Ponte\|ADR-019]] | [[EP-08 Observabilidade e Resumo para o Agente\|EP-08]] |
| RF-39 | Recusar conexões sem token e fora de ambiente de desenvolvimento | M | F0 | [[ADR-019 Isolamento e Segurança da Ponte\|ADR-019]] | [[EP-02 Protocolo da Ponte\|EP-02]] |
| RF-40 | API para mods registrarem inspetores e ações semânticas | S | F4 | [[Inspeção de Mods de Terceiros]] | [[EP-19 API Pública de Inspetores\|EP-19]] |
| RF-41 | Verificar sincronização: valor no servidor × valor exibido no cliente | S | F3 | D9 | [[EP-17 Sincronização Cliente-Servidor\|EP-17]] |
