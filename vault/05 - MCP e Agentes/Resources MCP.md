---
tipo: mcp
status: proposto
tags: [craftai, tipo/mcp, componente/mcp]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Catálogo de Ferramentas MCP]]", "[[Descoberta e Ferramentas Dinâmicas]]"]
---

# Resources MCP

Informação consultável e relativamente estável, exposta como **Resources** em vez de ferramentas.

| URI (proposta) | Conteúdo | Fase |
|---|---|---|
| `craftai://instance/info` | Versões (MC, NeoForge, Java), topologia, estado | F0 |
| `craftai://mods` | Mods carregados (id, versão) | F1 |
| `craftai://registry/{tipo}` | Blocos, itens, entidades, menus, block entities (paginado, filtrável por namespace) | F1 |
| `craftai://recipes/{tipo}` | Receitas por tipo (inclui receitas de mods) | F1 |
| `craftai://capabilities` | Capabilities conhecidas e quais blocos as expõem | F1 |
| `craftai://scenario/schema` | JSON Schema dos cenários | F2 |
| `craftai://scenarios` | Cenários do projeto: rascunhos, aprovados, modificados | F2 |
| `craftai://specs` | Specs de feature e cobertura por cenário | F2 |
| `craftai://runs/{id}` | Resumo de execução e índice de evidências | F1 |
| `craftai://guide` | Guia curto de uso para o agente (complementa as skills) | F1 |

## Observação
Nem todo cliente MCP usa Resources bem. Para cada Resource essencial existe uma ferramenta equivalente de leitura (RNF-14).
