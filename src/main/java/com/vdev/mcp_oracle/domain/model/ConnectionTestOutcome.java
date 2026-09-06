package com.vdev.mcp_oracle.domain.model;

/**
 * Result of an Oracle database connectivity probe.
 */
public record ConnectionTestOutcome(
    boolean successful,
    String message,
    Long latencyMs,
    String databaseType,
    String errorType
) {
    /**
     * Canonical constructor for Spec 002 tools and tests: (boolean, String, String).
     */
    public ConnectionTestOutcome(boolean success, String databaseType, String errorType) {
        this(
            success,
            success ? "Connected to " + (databaseType != null ? databaseType : "Oracle Database")
                    : "Connection failed" + (errorType != null ? ": " + errorType : ""),
            null,
            databaseType,
            errorType
        );
    }

    /**
     * Factory method for Spec 003 wizard outcomes.
     */
    public static ConnectionTestOutcome of(boolean successful, String message, Long latencyMs) {
        return new ConnectionTestOutcome(
            successful,
            message,
            latencyMs,
            successful ? "Oracle Database" : null,
            successful ? null : "CONNECTION_FAILED"
        );
    }

    public static ConnectionTestOutcome of(boolean successful, String message) {
        return of(successful, message, null);
    }

    /**
     * Alias for {@link #successful()} to maintain compatibility with legacy MCP contracts.
     */
    public boolean success() {
        return successful;
    }
}
