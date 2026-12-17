package dev.craftai.protocol;

/** Nomes dos métodos JSON-RPC trocados entre o servidor MCP e a ponte. */
public final class Methods {
    // ponte → MCP
    /** Primeira requisição da ponte após conectar: identifica a instância e valida token/versão. */
    public static final String BRIDGE_HELLO = "bridge.hello";
    /** Notificação de mudança de estado do jogo (ver {@link GameState}). */
    public static final String EVENT_STATE = "event.state";

    // MCP → ponte
    public static final String PING = "ping";
    /** Versões, mods carregados, estado do mundo. */
    public static final String GAME_INFO = "game.info";
    /** Encerramento gracioso do jogo. */
    public static final String GAME_STOP = "game.stop";

    // F1 — mundo e inspeção (servidor lógico)
    public static final String WORLD_GET_BLOCKS = "world.getBlocks";
    public static final String WORLD_SET_BLOCKS = "world.setBlocks";
    public static final String WORLD_GET_ENTITIES = "world.getEntities";
    public static final String INSPECT = "world.inspect";
    public static final String ITEMS_INSERT = "items.insert";
    public static final String ITEMS_EXTRACT = "items.extract";
    public static final String ENERGY_INSERT = "energy.insert";
    public static final String ENERGY_EXTRACT = "energy.extract";
    public static final String COMMAND_RUN = "command.run";
    public static final String TIME_CONTROL = "time.control";
    public static final String TIME_WAIT = "time.wait";
    public static final String WORLD_CHECK = "world.check";
    public static final String WORLD_SNAPSHOT = "world.snapshot";
    public static final String WORLD_CAPTURE = "world.capture";
    public static final String STRUCTURE_LOAD = "structure.load";
    public static final String WORLD_DIFF = "world.diff";
    public static final String TIME_WAIT_UNTIL = "time.waitUntil";
    public static final String EVENTS_POLL = "events.poll";
    public static final String SCENARIO_RUN = "scenario.run";
    public static final String SCENARIO_LIST = "scenario.list";
    public static final String PLAYER_USE = "player.use";
    public static final String PLAYER_BREAK = "player.break";
    public static final String BLOCK_RELOAD = "world.reload_block";
    public static final String INSPECTOR_ACTION = "world.inspector_action";
    public static final String MENU_OPEN = "menu.open";
    public static final String MENU_STATE = "menu.state";
    public static final String MENU_CLICK = "menu.click";
    public static final String MENU_BUTTON = "menu.button";
    public static final String MENU_CLOSE = "menu.close";

    // F1 — cliente (só em instância client)
    public static final String CLIENT_WORLD_OPEN = "client.worldOpen";
    public static final String CLIENT_STATE = "client.state";
    public static final String CLIENT_SCREENSHOT = "client.screenshot";
    public static final String[] CLIENT_METHODS = {CLIENT_WORLD_OPEN, CLIENT_STATE, CLIENT_SCREENSHOT};

    private Methods() {}
}
