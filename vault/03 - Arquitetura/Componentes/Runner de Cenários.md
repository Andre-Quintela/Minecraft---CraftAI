---
tipo: componente
componente: scenario-runner
linguagem: Java 25 (mod NeoForge)
fase_introducao: F2
status: aceito
tags: [craftai, tipo/componente, componente/testes]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-012 Cenários Declarativos sobre GameTest Nativo]]", "[[Integração com GameTest Nativo]]", "[[Asserções Tipadas]]"]
---

# Runner de Cenários

## Responsabilidades
- Registrar uma **função de teste genérica** no registry de funções do GameTest e gerar `test_instance`s a partir dos cenários ([[Integração com GameTest Nativo]]).
- Interpretar os passos do cenário ([[Modelo de Cenário]]) sobre o `GameTestHelper`.
- Avaliar [[Asserções Tipadas]], inclusive as "eventuais" (até N ticks).
- Delegar passos de cliente à [[Ponte Cliente]] (F1 screenshot; F3 GUI).
- Produzir `StepResult` com evidências ([[Persistência, Logs e Evidências]]).

## Notas
- O mesmo intérprete serve à exploração (`scenario.run` na instância persistente) e à regressão (servidor headless).
- O Java GameTest continua disponível para o que o formato não cobre.
