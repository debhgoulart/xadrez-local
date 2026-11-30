package com.chesslan.infrastructure.network.protocol;

/**
 * Exception raised when an incoming wire frame or message fails security/schema validation.
 */
public final class ProtocolException extends RuntimeException {

    private final String errorCode;

    public ProtocolException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ProtocolException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String errorCode() {
        return errorCode;
    }
}
