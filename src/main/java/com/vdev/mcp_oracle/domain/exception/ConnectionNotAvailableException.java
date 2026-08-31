package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when no active connection is configured or when the target connection is currently unavailable.
 * Maps to {@code NO_ACTIVE_CONNECTION} or {@code CONNECTION_NOT_AVAILABLE}.
 */
public class ConnectionNotAvailableException extends RuntimeException {

    private final String connectionId;

    public ConnectionNotAvailableException(String message) {
        super(message);
        this.connectionId = null;
    }

    public ConnectionNotAvailableException(String connectionId, String message) {
        super(message);
        this.connectionId = connectionId;
    }

    public String connectionId() {
        return connectionId;
    }
}
