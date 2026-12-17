---
tipo: requisitos
categoria: nao-funcional
status: aceito
tags: [craftai, tipo/requisito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[MOC Requisitos]]", "[[Requisitos Funcionais]]", "[[Métricas de Sucesso]]"]
---

# Requisitos Não Funcionais

Valores numéricos marcados com (h) são **hipóteses** a calibrar com medições na F0/F1.

| ID | Categoria | Requisito | Verificação |
|---|---|---|---|
| RNF-01 | Desempenho | Ação primitiva na instância persistente: p95 < 200 ms (h). Servidor headless pronto em < 60 s (h). Cenário simples < 5 s após o servidor pronto (h). | Benchmark no mod de exemplo |
| RNF-02 | Determinismo | O mesmo cenário, com a mesma seed e configuração, produz o mesmo resultado; taxa de flaky < 1% em 100 execuções | Job de estabilidade |
| RNF-03 | Segurança | Ponte só em `127.0.0.1`, com token por sessão; recusa fora de dev; nenhuma execução de código arbitrário ([[ADR-019 Isolamento e Segurança da Ponte]], [[ADR-010 Granularidade de Ferramentas e Comandos]]) | Testes de segurança |
| RNF-04 | Isolamento | Nunca ler nem escrever fora de `run/craftai/` e da pasta de testes designada; nunca tocar saves do usuário | Teste automatizado de caminhos |
| RNF-05 | Compatibilidade | MC/NeoForge 26.1.x, Java 25; desenvolvimento em Windows, Linux e macOS; CI em Linux ([[ADR-002 Alvo NeoForge 26.1]]) | Matriz de CI |
| RNF-06 | Observabilidade | Toda ação auditada com sessão, horário, tick, ferramenta, parâmetros e resultado | Inspeção do log |
| RNF-07 | Eficiência de tokens | Respostas MCP compactas, paginadas e com limite de tamanho; conteúdo pesado (logs, imagens, NBT grande) por referência a arquivo, com opção inline | Medir tamanho médio das respostas |
| RNF-08 | Robustez | Toda operação tem timeout; crash do jogo é detectado e reportado com o crash report; a sessão MCP sobrevive | Teste de falhas injetadas |
| RNF-09 | Extensibilidade | API pública versionada com SemVer; pontos de extensão documentados | Revisão de API |
| RNF-10 | Evolução do protocolo | Versão do protocolo negociada no handshake; incompatibilidade gera erro claro | Teste de handshake |
| RNF-11 | Usabilidade | Instalação em até 3 passos; primeiro teste em < 15 min (h) | Teste com usuário novo |
| RNF-12 | Reprodutibilidade | Cada execução registra versões, seed, configuração, hash dos cenários e das estruturas ([[Auditoria e Reprodutibilidade]]) | Reexecução a partir do registro |
| RNF-13 | Licenciamento | Código MIT; dependências com licenças compatíveis ([[ADR-001 Open Source com Licença MIT]]) | Checagem de licenças no build |
| RNF-14 | Portabilidade do agente | Nenhuma funcionalidade essencial exclusiva de um agente específico ([[ADR-017 Distribuição via Plugin Gradle e Skills]]) | Teste com um segundo cliente MCP |
| RNF-15 | Manutenibilidade | Código dependente de versão do Minecraft isolado em adaptadores ([[Registro de Riscos]] R-04) | Revisão de arquitetura |
