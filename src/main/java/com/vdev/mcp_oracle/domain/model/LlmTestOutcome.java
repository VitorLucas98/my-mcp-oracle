package com.vdev.mcp_oracle.domain.model;

/**
 * Result of an LLM provider connectivity probe.
 */
public record LlmTestOutcome(
    boolean success,
    String modelId,
    String errorType,
    String message,
    Long latencyMs
) {
    /**
     * Canonical constructor for Spec 002 tools and tests: (boolean, String, String).
     */
    public LlmTestOutcome(boolean success, String modelId, String errorType) {
        this(
            success,
            modelId,
            errorType,
            success ? "Connected successfully to " + (modelId != null ? modelId : "LLM provider")
                    : "Connection test failed" + (errorType != null ? ": " + errorType : ""),
            null
        );
    }

    /**
     * Factory method for Spec 003 wizard outcomes with latency.
     */
    public static LlmTestOutcome of(boolean success, String message, Long latencyMs) {
        return new LlmTestOutcome(
            success,
            success ? message : null,
            success ? null : "LLM_CONNECTION_FAILED",
            message,
            latencyMs
        );
    }

    public static LlmTestOutcome of(boolean success, String message) {
        return of(success, message, null);
    }

    /**
     * Alias for {@link #success()} matching Thymeleaf fragment expectations.
     */
    public boolean successful() {
        return success;
    }
}
