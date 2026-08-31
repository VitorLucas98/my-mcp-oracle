package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when a database connectivity test fails.
 * Maps to {@code CONNECTION_TEST_FAILED}.
 */
public class ConnectionTestFailedException extends RuntimeException {

    private final String errorType;

    public ConnectionTestFailedException(String message, String errorType) {
        super(message);
        this.errorType = errorType;
    }

    public ConnectionTestFailedException(String message, String errorType, Throwable cause) {
        super(message, cause);
        this.errorType = errorType;
    }

    public String errorType() {
        return errorType;
    }
}
