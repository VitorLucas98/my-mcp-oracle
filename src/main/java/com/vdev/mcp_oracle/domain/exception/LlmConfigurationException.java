package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when a submitted LLM provider configuration fails validation.
 * Maps to {@code LLM_CONFIGURATION_ERROR}.
 */
public class LlmConfigurationException extends RuntimeException {

    private final String fieldName;

    public LlmConfigurationException(String message) {
        super(message);
        this.fieldName = null;
    }

    public LlmConfigurationException(String fieldName, String reason) {
        super("Invalid LLM configuration for '" + fieldName + "': " + reason);
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}
