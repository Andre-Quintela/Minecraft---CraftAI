---
tipo: autonomia
status: aceito
tags: [craftai, tipo/autonomia]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Relatórios]]", "[[Persistência, Logs e Evidências]]", "[[Asserções Tipadas]]"]
---

# Diagnóstico e Pacote de Evidências

## Conteúdo do pacote de evidências (por falha)
| Item | Para que serve |
|---|---|
| Cenário, passo e asserção que falharam | Localização |
| Esperado × obtido, tick da falha | Natureza da diferença |
| Snapshot da arena no tick da falha (e no início) + diff | Estado do mundo |
| Estado detalhado dos alvos (capabilities, inspetor, NBT resumido) | Estado da máquina |
| Logs do intervalo do cenário (WARN+), exceções com stacktrace | Causa provável |
| Screenshot(s), quando houver ponte cliente | Evidência visual |
| Linha do tempo: passos executados por tick | Sequência |
| `run.json`: versões, seed, hashes, configuração | Reprodução |
| Contador de falhas consecutivas desta asserção | Escalonamento |

## Heurísticas que o CraftAI pré-computa (determinísticas)
- Exceção lançada durante o cenário → destacada no topo.
- Valor "quase certo" (por exemplo, 1 de 2 itens) → indicado como falha parcial.
- Bloco alvo ausente ou trocado → indicado como problema de setup, não de lógica.
- Cenário aprovado modificado → destacado antes de tudo.

## Responsabilidade do agente
Formular hipóteses a partir das evidências, separando **fato observado**, **hipótese** e **sugestão** ([[Pacote de Skills para Agentes]]).
