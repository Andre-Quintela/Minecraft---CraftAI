package dev.craftai.protocol;

/**
 * Códigos de erro do CraftAI (vault: "Sessões, Erros e Timeouts").
 * Valores no intervalo reservado a aplicações do JSON-RPC (-32000 a -32099) + códigos padrão.
 */
public enum ErrorCode {
    PARSE_ERROR(-32700),
    INVALID_REQUEST(-32600),
    METHOD_NOT_FOUND(-32601),
    INVALID_ARGUMENT(-32602),
    INTERNAL_ERROR(-32603),

    NOT_READY(-32001),
    NOT_TEST_WORLD(-32002),
    CHUNK_NOT_LOADED(-32003),
    TIMEOUT(-32004),
    GAME_CRASHED(-32005),
    PROTOCOL_MISMATCH(-32006),
    RESTART_REQUIRED(-32007),
    BUILD_FAILED(-32008),
    UNAUTHORIZED(-32009),
    DISCONNECTED(-32010);

    private final int code;

    ErrorCode(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static ErrorCode fromCode(int code) {
        for (ErrorCode c : values()) {
            if (c.code == code) return c;
        }
        return INTERNAL_ERROR;
    }
}
