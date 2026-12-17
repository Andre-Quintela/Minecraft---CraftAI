---
tipo: adr
id: ADR-024
status: aceito
decisoes_origem: [D41]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Modelo de Cenário]]", "[[EP-10 Formato de Cenário e Intérprete GameTest]]"]
---

# ADR-024 — Cenários escritos em YAML, validados por JSON Schema

## Status
Aceito (2026-12-16), aprovado pelo usuário após a entrevista.

## Contexto
O formato precisa ser gerado pelo agente, lido por humanos em PR e validado antes de rodar.

## Decisão
Cenários em **YAML**, com um **JSON Schema publicado** (validação, autocompletar no editor, documentação das ações). Internamente o intérprete trabalha com o modelo já desserializado; JSON também é aceito.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens |
|---|---|---|
| YAML + JSON Schema | Legível; comentários; diffs limpos | Armadilhas de YAML (tipos implícitos) |
| JSON puro | Sem ambiguidade; nativo do datapack | Sem comentários; verboso |
| DSL própria | Expressiva | Parser, tooling e curva de aprendizado |
| mcfunction estendido (estilo PackTest) | Familiar para quem faz datapacks | Pouco estruturado para asserções ricas |
