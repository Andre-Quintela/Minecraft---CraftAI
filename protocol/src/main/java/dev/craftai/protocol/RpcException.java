package dev.craftai.protocol;

/** Erro JSON-RPC com código do CraftAI. */
public class RpcException extends RuntimeException {
    private final ErrorCode code;

    public RpcException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public RpcException(ErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public ErrorCode code() {
        return code;
    }

    @Override
    public String toString() {
        return code + ": " + getMessage();
    }
}
