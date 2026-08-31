package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when a submitted connection configuration fails structural validation.
 * Maps to {@code INVALID_CONNECTION_CONFIGURATION}.
 */
public class InvalidConnectionConfigurationException extends RuntimeException {

    private final String fieldName;

    public InvalidConnectionConfigurationException(String message) {
        super(message);
        this.fieldName = null;
    }

    public InvalidConnectionConfigurationException(String fieldName, String reason) {
        super("Invalid connection configuration for '" + fieldName + "': " + reason);
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}
