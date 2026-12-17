---
tipo: adr
id: ADR-019
status: aceito
decisoes_origem: [D32]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Modelo de Ameaças]]", "[[Isolamento de Mundos]]", "[[Auditoria e Reprodutibilidade]]"]
---

# ADR-019 — Isolamento de mundos e segurança da ponte

## Status
Aceito (2026-12-16; aceito sem objeção durante a entrevista)

## Decisão
1. Mundos de teste vivem num diretório próprio (`run/craftai/`), nunca nos saves do usuário.
2. Cada execução de regressão usa uma **cópia efêmera** do mundo/arena.
3. A ponte escuta **apenas em localhost**, com **token gerado por sessão** pelo servidor MCP e passado ao jogo na inicialização.
4. A ponte **recusa funcionar fora de ambiente de desenvolvimento** (fora das runs injetadas pelo plugin).
5. Toda ação do agente é registrada num **log de auditoria** (sessão, horário, tick, ferramenta, parâmetros, resultado).

## Consequências
- Cobre as ameaças T1 a T5 de [[Modelo de Ameaças]].
- O modo "persistente" também precisa ficar dentro de `run/craftai/`.
