---
tipo: seguranca
status: aceito
tags: [craftai, tipo/seguranca]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-019 Isolamento e Segurança da Ponte]]", "[[Persistência, Logs e Evidências]]"]
---

# Isolamento de Mundos

- Todos os mundos do CraftAI vivem em `run/craftai/worlds/` ([[Persistência, Logs e Evidências]]).
- Um **mundo de teste** é marcado por um arquivo/flag criado pelo CraftAI na criação do mundo. A [[Ponte Servidor]] verifica a marca antes de permitir comandos arbitrários e operações destrutivas (`NOT_TEST_WORLD`).
- Execuções de regressão usam **cópia efêmera** por execução, apagada ao final (configurável para depuração).
- O mundo persistente de exploração pode ser **resetado** por ferramenta (recria a partir do preset).
- Nenhuma ferramenta aceita caminho de arquivo arbitrário; caminhos são sempre relativos às pastas do CraftAI.
