---
tipo: estrategia
status: aceito
tags: [craftai, tipo/estrategia]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Panorama de Soluções Existentes]]", "[[ADR-020 Construção do Zero com Foco em QA]]"]
---

# Posicionamento e Diferenciais

## Leitura do mercado (detalhes em [[Panorama de Soluções Existentes]])
- **"Um MCP para controlar o Minecraft" já é commodity.** Há vários mods MCP dentro do jogo (yamcmcp e BBMCP com NeoForge; MCP Fabric, MMCP e outros com Fabric) e bots via Mineflayer ([[MCPs para Minecraft]]).
- **Frameworks de teste existem, mas sem IA e com pouca cobertura de cliente no NeoForge:** GameTest vanilla, testframework do NeoForge, client gametest do Fabric, PackTest ([[GameTest e Testframeworks]]).
- **Ninguém liga as duas coisas.**

## Diferenciais do CraftAI
| Diferencial | Existentes (MCP) | Existentes (testes) | CraftAI |
|---|---|---|---|
| Agente controla o jogo | ✅ | ❌ | ✅ |
| Sobrevive a reinícios do jogo (MCP externo) | ❌ | — | ✅ |
| Inicia/encerra instâncias | ❌ | parcial (Gradle) | ✅ |
| Exploração vira teste de regressão | ❌ | ❌ | ✅ |
| Regressão determinística sem IA | ❌ | ✅ | ✅ (GameTest nativo) |
| Controle de tempo determinístico | ❌ | parcial | ✅ |
| Testes de cliente (screenshot, GUI) no NeoForge | parcial | ❌ (hipótese) | ✅ |
| Trava contra adulteração de testes | ❌ | ❌ | ✅ |
| Rastreabilidade spec → teste → evidência | ❌ | ❌ | ✅ |
| Pacote de evidências e relatórios para agente e CI | ❌ | parcial | ✅ |

## Frase de posicionamento
"O CraftAI não é mais um MCP para Minecraft: é o **ciclo de QA** que faltava entre o agente que escreve o mod e o jogo que precisa provar que funciona."

## Estratégia de adoção
1. Resolver o próprio fluxo do autor com o [[Mod de Exemplo]].
2. Demo pública: agente implementa uma máquina, valida e gera regressão sem o humano abrir o jogo.
3. Documentação e skills para a comunidade ([[EP-20 Documentação e Comunidade]]).
4. API de inspetores para autores de mods populares ([[EP-19 API Pública de Inspetores]]).
