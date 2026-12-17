---
tipo: componente
componente: bridge-client
linguagem: Java 25 (mod NeoForge)
fase_introducao: F1
status: aceito
tags: [craftai, tipo/componente, componente/ponte]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-022 Screenshot Antecipada no Roadmap]]", "[[GUIs e Menus]]", "[[Validação Visual]]"]
---

# Ponte Cliente

Parte do mod `bridge` que roda no **cliente físico**.

## Responsabilidades
- **F1 (mínima):** conexão própria com o MCP; posicionar câmera e jogador; capturar screenshot com parâmetros (resolução, FOV, ocultar HUD) ([[ADR-022 Screenshot Antecipada no Roadmap]]).
- **F3:** abrir e operar GUIs semanticamente ([[GUIs e Menus]]); ler o que o cliente exibe para validar sincronização ([[EP-17 Sincronização Cliente-Servidor]]).
- **F4:** cena de captura padronizada para golden images ([[Validação Visual]]).

## Notas técnicas
- Screenshots são feitas na render thread, ao fim de um frame, depois de garantir que os chunks ao redor foram renderizados (espera por "chunks compilados" — mecanismo a investigar).
- Em CI, roda com cliente headless (HeadlessMC/Xvfb, [[CI e Execução Headless]]).
