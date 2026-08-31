package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when a requested connection profile identifier does not exist.
 * Maps to {@code CONNECTION_NOT_FOUND}.
 */
public class ConnectionNotFoundException extends RuntimeException {

    private final String connectionId;

    public ConnectionNotFoundException(String connectionId) {
        super("Connection profile not found: " + connectionId);
        this.connectionId = connectionId;
    }

    public String connectionId() {
        return connectionId;
    }
}
