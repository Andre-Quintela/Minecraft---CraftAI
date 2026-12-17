---
tipo: integracao
status: aceito
tags: [craftai, tipo/integracao]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[ADR-008 Interação Semântica com GUIs]]", "[[EP-15 GUI Semântica]]", "[[Ponte Cliente]]"]
---

# GUIs e Menus

Decisão em [[ADR-008 Interação Semântica com GUIs]]. Implementação na F3 ([[EP-15 GUI Semântica]]).

## Implementação (v1, 2026-12-17) — servidor, via FakePlayer
A primeira entrega roda **no servidor**, sem cliente: um FakePlayer dedicado abre o menu e os cliques passam por
`AbstractContainerMenu.clicked` — o mesmo caminho do pacote de clique do cliente. Isso cobre a lógica da GUI (filtros de
slot, shift+clique, sincronização de data slots) também no GameTest e no CI.

- **Abertura:** primeiro o clique direito real com a mão vazia (`useItemOn`, exercita o código do mod). O
  `FakePlayer.openMenu` do NeoForge não cria menu, então, se nada abriu, o menu é criado pelo `MenuProvider` do bloco
  (`BlockState.getMenuProvider` ou o block entity) e atribuído a `containerMenu`. A resposta diz `openedVia`.
- **Sessões:** cada execução de cenário tem o próprio jogador de GUI (perfil derivado do id + origem), porque o GameTest
  roda cenários em paralelo; as ferramentas MCP usam uma sessão global. O jogador de `player_use` (que limpa o
  inventário a cada ação) é outro.
- **Validade:** antes de cada operação o menu é conferido com `stillValid`; se o bloco sumiu, o menu é fechado e o erro diz isso.
- **Data slots:** lidos por reflexão do campo `dataSlots` de `AbstractContainerMenu` (não há getter público).

### Ferramentas MCP
`gui_open {pos, inventory?}`, `gui_state {includeEmpty?}`, `gui_click {slot, mode?, button?}`, `gui_button {id}`,
`gui_close` — ver [[Catálogo de Ferramentas MCP]].

### Em cenários
Passos `gui_open`, `gui_click`, `gui_button {id, accepted?}`, `gui_close` e a família de condição
`gui: {open?, type?, slot? | carried: true | data: i, item?, empty?, N}` ([[Modelo de Cenário]], [[Asserções Tipadas]]).
Na falha, o pacote de evidências inclui o estado do menu. Exemplo: `example-mod/src/craftai/scenarios/crusher/gui.yaml`
(R11 do triturador), que derruba o bug plantado `gui_accepts_any`.

### Com o jogador real (2026-12-17)
Numa instância `client` (singleplayer), `gui_open {as: player}` usa o jogador real do servidor integrado: ele é
posicionado sobre o bloco e o clique direito real abre a tela no cliente (`openedVia: player_open`). `gui_click` e
`gui_button` agem no menu do servidor e o vanilla sincroniza o cliente; `gui_state` inclui `sync` — comparação do
menu do cliente (tipo, slots, cursor, data slots) com o do servidor, esperando a convergência ([[EP-17 Sincronização Cliente-Servidor]]).
`screenshot {gui: true}` captura a tela aberta sem mover a câmera. Com `inventory`, o inventário do jogador real é
substituído (mundo de teste); sem ele, fica como está.

### Ainda não
- Cenários de regressão com o jogador real (precisam de cliente no CI); o desenho da tela em si é escopo de golden image (F4).
- Papéis de slot vêm só como `block`/`player`; papéis finos (input/output) dependem da API de inspetores (R-05).

## Modelo semântico (desenho original)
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
