package dev.craftai.protocol;

/** Versão do protocolo da ponte, negociada no handshake (RNF-10). */
public final class ProtocolVersion {
    /** Incrementar a cada mudança incompatível de mensagens. */
    public static final int CURRENT = 1;

    /** Propriedades de sistema injetadas pelo plugin Gradle na instância do jogo. */
    public static final String PROP_URL = "craftai.url";
    public static final String PROP_TOKEN = "craftai.token";
    public static final String PROP_INSTANCE = "craftai.instance";

    /** Cabeçalho HTTP usado no upgrade do WebSocket para autenticar a ponte. */
    public static final String TOKEN_HEADER = "X-CraftAI-Token";

    private ProtocolVersion() {}
}
