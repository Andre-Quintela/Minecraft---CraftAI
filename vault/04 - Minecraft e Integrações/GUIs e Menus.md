---
tipo: integracao
status: aceito
tags: [craftai, tipo/integracao]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-008 Interação Semântica com GUIs]]", "[[EP-15 GUI Semântica]]", "[[Ponte Cliente]]"]
---

# GUIs e Menus

Decisão em [[ADR-008 Interação Semântica com GUIs]]. Implementação na F3 ([[EP-15 GUI Semântica]]).

## Modelo semântico
Uma GUI aberta é descrita ao agente como:
```yaml
menu: examplemod:crusher
slots:
  - { index: 0, role: input,  item: minecraft:iron_ore, count: 1 }
  - { index: 1, role: output, item: null }
  - { index: 2, role: player_inventory_start }
data:                 # ContainerData sincronizado
  progress: 120
  maxProgress: 200
buttons: [ { id: 0, label: "Auto-eject" } ]   # quando identificável
screenshot: evidence/gui-crusher-0001.png
```

## Operações
- `gui.open(pos)`: abre como jogador do cliente.
- `gui.click(slot, button, mode)`: equivalente aos cliques de slot (pegar, shift-clique, trocar).
- `gui.pressButton(id)`: botões de menu.
- `gui.read()`: estado semântico + screenshot opcional.
- `gui.close()`.

## Limitações conhecidas
- Papéis de slot (input/output) nem sempre são deduzíveis; inspetores do mod podem declarar (R-05).
- Widgets puramente client-side (abas, campos de texto customizados) não têm representação semântica.
