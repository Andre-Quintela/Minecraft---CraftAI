package dev.craftai.protocol;

/** Estados do jogo reportados pela ponte via {@link Methods#EVENT_STATE}. */
public enum GameState {
    /** Jogo inicializado (menu principal no cliente; servidor iniciando no dedicado). */
    READY,
    /** Um mundo/servidor lógico está carregado e aceitando comandos. */
    WORLD_LOADED,
    /** O mundo foi descarregado. */
    WORLD_UNLOADED,
    /** O jogo está encerrando. */
    STOPPING;

    public String wire() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static GameState fromWire(String value) {
        return valueOf(value.toUpperCase(java.util.Locale.ROOT));
    }
}
