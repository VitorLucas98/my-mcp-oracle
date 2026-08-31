package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when an LLM provider identifier is not found or when a provider type has no implementation.
 * Maps to {@code LLM_PROVIDER_NOT_FOUND}.
 */
public class LlmProviderNotFoundException extends RuntimeException {

    private final String providerId;

    public LlmProviderNotFoundException(String message) {
        super(message);
        this.providerId = null;
    }

    public LlmProviderNotFoundException(String providerId, String message) {
        super(message);
        this.providerId = providerId;
    }

    public String providerId() {
        return providerId;
    }
}
