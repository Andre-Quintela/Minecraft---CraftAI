---
tipo: adr
id: ADR-012
status: aceito
decisoes_origem: [D20, D22, D23]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Modelo de Cenário]]", "[[Integração com GameTest Nativo]]", "[[Arenas e Structure Templates]]", "[[Runner de Cenários]]"]
---

# ADR-012 — Cenários declarativos executados sobre o GameTest nativo

## Status
Aceito (2026-12-16)

## Contexto
- **Fato:** desde a 1.21.5 (snapshot 25w03a) o GameTest vanilla é baseado em registry: `test_instance` e `test_environment` são definidos em **JSON de datapack** e apontam para funções de teste registradas; o comando `/test` e o servidor de GameTest executam tudo ([docs NeoForge](https://docs.neoforged.net/docs/misc/gametest)).
- **Fato:** o schema desses JSON mudou entre snapshots (25w04a, 25w44a).
- Escrever um GameTest Java para cada teste exige compilar e gera código menos revisável.

## Decisão
1. Um **cenário CraftAI** é um arquivo declarativo (formato em [[ADR-024 Cenários em YAML com JSON Schema]]) executado como **test instance nativo**, que aponta para uma **função intérprete genérica** do CraftAI.
2. Passos que exigem cliente (screenshot, GUI) rodam no **runner de cliente** do CraftAI, fora do GameTest de servidor.
3. **Java GameTest** continua disponível como escape hatch para casos que o formato não cobre.
4. **Arenas:** setup simples por passos declarativos; montagens complexas como **structure templates (.nbt)** capturados da exploração.
5. Cenários, estruturas e manifestos ficam **no repositório do mod**, num source set de teste, e são revisados em PR.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Java GameTest gerado | Poder total; nada de runner próprio | Compilação; pouco legível | Atrito para o agente e o revisor |
| Runner 100% próprio | Controle total | Reinventa o GameTest; fora do ecossistema | Duplicação |
| Só structure templates | Padrão GameTest | Binário, ruim de revisar | Usado só para montagens complexas |
| Testes fora do repo do mod | Desacoplado | Dessincroniza do código | Rastreabilidade pior |

## Consequências
- Positivas: testes rodam no `/test` e no CI padrão; criar teste novo não exige compilar.
- Negativas: o intérprete é acoplado ao schema do GameTest de cada versão ([[Registro de Riscos]] R-04).
