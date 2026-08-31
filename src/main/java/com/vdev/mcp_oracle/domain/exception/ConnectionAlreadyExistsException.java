package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when attempting to register a connection with an identifier that already exists.
 * Maps to {@code CONNECTION_ALREADY_EXISTS}.
 */
public class ConnectionAlreadyExistsException extends RuntimeException {

    private final String connectionId;

    public ConnectionAlreadyExistsException(String connectionId) {
        super("Connection profile already exists: " + connectionId);
        this.connectionId = connectionId;
    }

    public String connectionId() {
        return connectionId;
    }
}
