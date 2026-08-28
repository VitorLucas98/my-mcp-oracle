package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when query execution exceeds the configured timeout
 * (research.md §6–7). Maps to the {@code QUERY_TIMEOUT} error code
 * (contracts/errors.md).
 */
public class QueryTimeoutException extends RuntimeException {

    private final int timeoutSeconds;

    public QueryTimeoutException(int timeoutSeconds, Throwable cause) {
        super("Query execution exceeded the configured timeout of " + timeoutSeconds + "s", cause);
        this.timeoutSeconds = timeoutSeconds;
    }

    public int timeoutSeconds() {
        return timeoutSeconds;
    }
}
