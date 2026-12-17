---
tipo: riscos
status: vivo
tags: [craftai, tipo/riscos]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Status do Planejamento]]", "[[Modelo de Ameaças]]"]
---

# Registro de Riscos

Escala: Probabilidade (P) e Impacto (I) de 1 a 3. Exposição = P × I.

| ID | Risco | P | I | Exp. | Mitigação | Gatilho de revisão |
|---|---|---|---|---|---|---|
| R-01 | **Não-determinismo** (ordem de ticks, chunks, aleatoriedade, threads) gera testes flaky | 3 | 3 | 9 | [[Controle de Tempo e Determinismo]]: seed fixa, `/tick freeze/step`, arenas carregadas, regras de jogo fixadas; medir taxa de flaky (RNF-02) | Taxa de flaky > 1% |
| R-02 | `/tick freeze/step` interage mal com o executor de GameTest | 2 | 3 | 6 | Spike técnico no início da F2; fallback: contagem de ticks pelo helper do GameTest | Spike falhar |
| R-03 | Golden images instáveis entre GPU, driver e SO | 3 | 2 | 6 | Cena de captura padronizada, tolerância perceptual, imagens de referência por ambiente de CI | F4 |
| R-04 | APIs do GameTest/NeoForge mudam entre versões (schema mudou em 25w04a, 25w44a) | 3 | 2 | 6 | Adaptadores por versão isolados; testes do próprio framework; [[EP-21 Migração para 26.3]] | Nova versão do MC |
| R-05 | GUIs com widgets puramente client-side não são cobertas pela camada semântica | 2 | 2 | 4 | Screenshot como evidência; API de inspetores para o mod expor estado | F3 |
| R-06 | FakePlayer se comporta diferente de um jogador real | 2 | 2 | 4 | Cenários críticos também na camada cliente; documentar divergências conhecidas | Bug escapar |
| R-07 | Bugs de rede (cliente remoto + servidor dedicado) fora do MVP | 2 | 2 | 4 | Topologia em rede no roadmap pós-MVP | Demanda de usuários |
| R-08 | Agente contorna a trava de testes aprovados (por exemplo, editando o manifesto) | 2 | 3 | 6 | Aprovação exige comando humano; manifesto e cenários protegidos por CODEOWNERS e review; CI marca divergência ([[Proteção de Testes Aprovados]]) | Incidente |
| R-09 | SDK MCP Java atrasado em relação à especificação | 2 | 2 | 4 | Camada fina sobre o SDK; acompanhar releases | Nova versão da spec MCP |
| R-10 | Framework "encaixa" só no mod de exemplo | 2 | 3 | 6 | Validação com mod de terceiros antes da 1.0 ([[ADR-021 Mod de Exemplo como Piloto]]) | Antes da 1.0 |
| R-11 | Custo de tokens alto na exploração (respostas grandes, screenshots) | 3 | 2 | 6 | Respostas compactas, paginação, lotes ([[Catálogo de Ferramentas MCP]]), RNF-07 | Sessões caras |
| R-12 | Tempo de inicialização via Gradle torna o ciclo lento | 2 | 2 | 4 | Instância persistente, daemon, configuration cache; medir na F0 | > 90 s |
| R-13 | Concorrência: MCP externos de Minecraft evoluem para testes | 2 | 2 | 4 | Foco nos diferenciais ([[Posicionamento e Diferenciais]]) | Lançamento concorrente |
| R-14 | Projeto de uma pessoa só; escopo grande | 3 | 3 | 9 | Fases pequenas com critério de saída; MVP sem cliente completo; backlog priorizado | Atraso de fase |
| R-15 | Ponte embutida acidentalmente em jar de produção | 1 | 3 | 3 | Plugin injeta só em runs de dev; ponte recusa fora de dev ([[ADR-019 Isolamento e Segurança da Ponte]]) | — |
