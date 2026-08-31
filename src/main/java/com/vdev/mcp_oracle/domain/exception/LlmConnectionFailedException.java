package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when an LLM provider connectivity probe fails.
 * Maps to {@code LLM_CONNECTION_FAILED}.
 */
public class LlmConnectionFailedException extends RuntimeException {

    public LlmConnectionFailedException(String message) {
        super(message);
    }

    public LlmConnectionFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
