---
tipo: componente
componente: bridge-server
linguagem: Java 25 (mod NeoForge)
fase_introducao: F0
status: aceito
tags: [craftai, tipo/componente, componente/ponte]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Protocolo da Ponte]]", "[[Jogador Simulado]]", "[[Inspeção de Mods de Terceiros]]", "[[Controle de Tempo e Determinismo]]"]
---

# Ponte Servidor

Parte do mod `bridge` que roda no **servidor lógico** (integrado ou dedicado).

## Responsabilidades
- Endpoint do [[Protocolo da Ponte]] do lado servidor.
- Leitura e escrita de mundo: blocos, blockstates, block entities, entidades.
- Capabilities do NeoForge: itens, energia, fluidos ([[Inspeção de Mods de Terceiros]]).
- FakePlayer ([[Jogador Simulado]]).
- Controle de tempo `/tick` ([[Controle de Tempo e Determinismo]]).
- Captura de logs, exceções e eventos.
- Verificar se o mundo atual é um **mundo de teste** antes de comandos arbitrários ([[Isolamento de Mundos]]).
- Recusar operação fora de ambiente de dev ([[ADR-019 Isolamento e Segurança da Ponte]]).

## Não é responsabilidade
- Render, câmera, GUI (é da [[Ponte Cliente]]).

## Notas técnicas
- Toda operação é agendada na server thread; a resposta só sai após o tick em que foi aplicada.
- Adaptadores por versão isolam APIs voláteis (RNF-15).
