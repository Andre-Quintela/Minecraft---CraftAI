---
tipo: mcp
status: proposto
tags: [craftai, tipo/mcp]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[Inspeção de Mods de Terceiros]]", "[[EP-19 API Pública de Inspetores]]"]
---

# Descoberta e Ferramentas Dinâmicas

## Como o agente descobre o que pode fazer
1. **Lista de ferramentas MCP** com descrições escritas para LLM (o quê, quando usar, custo).
2. `craftai://guide` e as [[Pacote de Skills para Agentes|skills]] explicam o fluxo.
3. Resources de registros e capabilities dizem **o que existe** no jogo carregado.
4. `inspect` num bloco diz **o que é possível** com ele (capabilities, campos e ações do inspetor).

## Ferramentas dinâmicas (F4)
- Ações registradas por mods via API de inspetores aparecem **como ações genéricas** (`inspector_action { pos, action, args }`, implementada em 2026-12-17) e não como novas ferramentas MCP. Isso evita explodir a lista de ferramentas e invalidar o cache do cliente quando a instância reinicia.
- A notificação MCP de mudança de lista de ferramentas só é usada se a lista base mudar (por exemplo, após handshake com versão de protocolo diferente).
