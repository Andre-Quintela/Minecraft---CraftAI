---
tipo: integracao
status: aceito
tags: [craftai, tipo/integracao]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-007 Jogador Simulado por Camadas]]", "[[Ponte Servidor]]", "[[Ponte Cliente]]"]
---

# Jogador Simulado

Decisão em [[ADR-007 Jogador Simulado por Camadas]].

| Ação | Camada servidor (FakePlayer) | Camada cliente (jogador real) |
|---|---|---|
| Usar item / clique direito em bloco | ✅ | ✅ |
| Quebrar / colocar como jogador | ✅ | ✅ |
| Inserir/extrair itens de máquina | ✅ (via capability ou interação) | ✅ via GUI (F3) |
| Abrir GUI e clicar em slots | ⚠️ menu só no servidor, sem tela | ✅ (F3) |
| Movimento, câmera, input de teclado | ❌ | ✅ |
| Validar render / HUD | ❌ | ✅ |

## Regras
- O cenário declara a camada de cada passo (`as: fake` ou `as: client`); o padrão é `fake`.
- FakePlayer tem UUID e nome fixos para reprodutibilidade, inventário próprio e permissões configuráveis.
- Divergências conhecidas entre FakePlayer e jogador real são documentadas aqui à medida que forem descobertas (R-06).

## Divergências conhecidas
- (nenhuma registrada ainda)
