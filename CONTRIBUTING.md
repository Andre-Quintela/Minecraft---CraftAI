# Contribuindo com o CraftAI

Obrigado pelo interesse! O projeto está em fase inicial (F0/F1), então mudanças de arquitetura são esperadas.

## Antes de começar
- A documentação de engenharia vive em [`vault/`](vault/) (abra a pasta no Obsidian). As **ADRs** em
  `vault/11 - Decisões Arquiteturais (ADRs)/` são a fonte da verdade das decisões.
- Mudanças que contrariem uma ADR aceita precisam de uma nova ADR (ou de uma emenda) no mesmo PR.

## Ambiente
- JDK 25 (o Gradle resolve via toolchain; o daemon roda com qualquer JDK 17+).
- `./gradlew build` compila tudo e roda os testes unitários.
- `./gradlew :mcp-server:fatJar` gera `mcp-server/build/libs/craftai-mcp.jar`.

## Regras do projeto
- **O CraftAI não altera código-fonte** do mod testado nem aprova testes (ADR-014, ADR-015).
- **A ponte só existe em desenvolvimento**: nada de código da ponte em produção (ADR-017, ADR-019).
- Ferramentas MCP devem ser **tipadas e compactas**; nada de execução de código arbitrário (ADR-010).
- Mensagens voltadas ao agente: claras, com o próximo passo sugerido (`nextStep`) quando houver erro.

## Pull requests
- Um assunto por PR, com descrição do *porquê*.
- Inclua testes unitários quando possível; para comportamento no jogo, descreva a validação feita via MCP.
- Atualize a nota correspondente no Vault quando mudar um comportamento documentado.
