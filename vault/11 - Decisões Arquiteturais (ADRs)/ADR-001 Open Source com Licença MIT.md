---
tipo: adr
id: ADR-001
status: aceito
decisoes_origem: [D1, D31]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Visão do Produto]]", "[[Problema e Público-alvo]]", "[[ADR-017 Distribuição via Plugin Gradle e Skills]]"]
---

# ADR-001 — Open source desde o início, licença MIT

## Status
Aceito (2026-12-16)

## Contexto
O CraftAI nasce de uma dor pessoal (validação manual de mods), mas a mesma dor atinge qualquer modder que usa agentes de IA. O ecossistema NeoForge é majoritariamente open source, e ferramentas de desenvolvimento ganham adoção por serem abertas e gratuitas.

## Decisão
O projeto é **open source desde o primeiro commit**, sob licença **MIT**.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Uso próprio primeiro | Menos exigência de API/docs | Retrabalho ao abrir; decisões ad-hoc | Usuário quer comunidade desde já |
| Comercial | Possível receita | Atrito de adoção; suporte | Fora do objetivo |
| Apache-2.0 | Concessão de patentes | Mais verbosa | Usuário preferiu simplicidade |
| LGPL (igual ao NeoForge) | Melhorias retornam | Atrito para alguns usuários | Usuário preferiu permissividade |

## Consequências
- Positivas: adoção facilitada; contribuições externas possíveis.
- Negativas / custos: API pública, documentação, versionamento semântico e estabilidade de protocolo viram **requisitos de primeira classe** ([[Requisitos Não Funcionais]] RNF-09, RNF-10, RNF-13).
- Dependências devem ter licenças compatíveis com MIT.
- Documentação pública (README, site) em inglês no futuro; este Vault permanece em português.

## Rastreabilidade
- Épicos: [[EP-20 Documentação e Comunidade]]
