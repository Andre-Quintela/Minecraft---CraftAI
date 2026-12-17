---
tipo: mcp
status: proposto
tags: [craftai, tipo/mcp]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Protocolo da Ponte]]", "[[Ciclo de Vida de Instâncias]]"]
---

# Sessões, Erros e Timeouts

## Sessão
- Uma **sessão CraftAI** = vida do processo do [[Servidor MCP]] para um projeto.
- A sessão sobrevive a reinícios do jogo; guarda: instância ativa, mundo, gravação em andamento, contagem de falhas por asserção (para [[Limites de Iteração e Escalonamento]]).
- Se o jogo reinicia no meio de uma gravação, a gravação marca uma quebra e continua.

## Taxonomia de erros (resposta ao agente)
| Código | Significado | Ação sugerida ao agente |
|---|---|---|
| `BUILD_FAILED` | Compilação falhou | Ler o erro e corrigir o código |
| `NOT_READY` | Instância não pronta / sem mundo | Aguardar ou abrir mundo |
| `NOT_TEST_WORLD` | Operação restrita fora de mundo de teste | Abrir mundo de teste |
| `INVALID_ARGUMENT` | Bloco, item ou posição inválidos | Consultar registros |
| `CHUNK_NOT_LOADED` | Região fora da área carregada | Usar área da arena |
| `TIMEOUT` | Operação excedeu o limite | Ver progresso; aumentar o limite com justificativa |
| `GAME_CRASHED` | Processo morreu | Ler o crash report anexado; corrigir; reiniciar |
| `PROTOCOL_MISMATCH` | Versões incompatíveis | Atualizar o CraftAI |
| `RESTART_REQUIRED` | Hot-swap insuficiente | `instance_restart` |

Toda mensagem de erro traz: o que aconteceu, por quê (se conhecido) e o próximo passo sugerido.

## Timeouts padrão (ajustáveis por configuração)
| Operação | Padrão |
|---|---|
| Chamada primitiva | 10 s |
| Inicialização da instância | 180 s |
| Abrir mundo | 60 s |
| `wait_until` | definido em ticks pelo chamador (obrigatório) |
| `scenario_run` | soma dos limites dos passos + margem |
