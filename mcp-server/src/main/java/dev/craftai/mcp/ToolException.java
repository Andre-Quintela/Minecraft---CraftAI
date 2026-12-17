package dev.craftai.mcp;

import dev.craftai.protocol.ErrorCode;

/** Falha de ferramenta com código, mensagem e próximo passo sugerido ao agente (vault: Sessões, Erros e Timeouts). */
final class ToolException extends RuntimeException {
    final ErrorCode code;
    final String nextStep;
    final String details;

    ToolException(ErrorCode code, String message, String nextStep) {
        this(code, message, nextStep, null);
    }

    ToolException(ErrorCode code, String message, String nextStep, String details) {
        super(message);
        this.code = code;
        this.nextStep = nextStep;
        this.details = details;
    }
}
