package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when submitted SQL text exceeds the configured maximum length,
 * before any parsing is attempted (FR-013). Maps to the
 * {@code QUERY_LIMIT_EXCEEDED} error code (contracts/errors.md).
 */
public class QueryLimitExceededException extends RuntimeException {

    private final int actualLength;
    private final int maxLength;

    public QueryLimitExceededException(int actualLength, int maxLength) {
        super("SQL length " + actualLength + " exceeds configured maximum " + maxLength);
        this.actualLength = actualLength;
        this.maxLength = maxLength;
    }

    public int actualLength() {
        return actualLength;
    }

    public int maxLength() {
        return maxLength;
    }
}
