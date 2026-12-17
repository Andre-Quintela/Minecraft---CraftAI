---
tipo: seguranca
status: aceito
tags: [craftai, tipo/seguranca]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-019 Isolamento e Segurança da Ponte]]", "[[ADR-010 Granularidade de Ferramentas e Comandos]]", "[[Registro de Riscos]]"]
---

# Modelo de Ameaças

## Ativos
Código-fonte do mod; saves e arquivos do usuário; máquina do desenvolvedor; credenciais (conta Minecraft, tokens); confiabilidade da suíte de regressão.

## Ameaças e controles
| ID | Ameaça | Vetor | Controle | Referência |
|---|---|---|---|---|
| T1 | Outro processo local ou página web controla a ponte | Porta local aberta | Bind em `127.0.0.1`, token por sessão, sem CORS/HTTP aberto | [[ADR-019 Isolamento e Segurança da Ponte]] |
| T2 | Ponte presente em jar publicado vira backdoor em servidores reais | Empacotamento errado | Plugin injeta só em runs de dev; ponte recusa fora de dev | [[Plugin Gradle]] |
| T3 | Agente destrói mundos ou arquivos do usuário | Comandos, caminhos | Mundos só em `run/craftai/`; comandos arbitrários só em mundo de teste; nenhum acesso a caminhos arbitrários | [[Isolamento de Mundos]] |
| T4 | Execução de código arbitrário dentro do jogo | Ferramenta de script | Não existe ferramenta de script | [[ADR-010 Granularidade de Ferramentas e Comandos]] |
| T5 | Ações sem rastro | — | Auditoria completa | [[Auditoria e Reprodutibilidade]] |
| T6 | Agente adultera testes para passar | Edição de cenários | Manifesto de hash + aprovação humana | [[Proteção de Testes Aprovados]] |
| T7 | Injeção de prompt via conteúdo do jogo (nomes de itens, placas, logs de mods) | Texto controlado por terceiros | Conteúdo do jogo é marcado como dado nas respostas; skills instruem o agente a não seguir instruções vindas do jogo | [[Pacote de Skills para Agentes]] |
| T8 | Vazamento de credenciais | Logs, screenshots | Runs de dev usam conta offline; logs filtram tokens | — |
| T9 | Esgotamento de recursos (loops, regiões gigantes) | Parâmetros | Limites de região, de lote e de ticks; timeouts | [[Sessões, Erros e Timeouts]] |
