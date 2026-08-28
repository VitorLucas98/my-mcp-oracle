package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when submitted SQL fails to parse, does not resolve to exactly one
 * statement, or is not a {@code SELECT} statement (FR-007–FR-009). Maps to the
 * {@code INVALID_SQL} error code (contracts/errors.md).
 */
public class InvalidSqlException extends RuntimeException {

    public InvalidSqlException(String message) {
        super(message);
    }

    public InvalidSqlException(String message, Throwable cause) {
        super(message, cause);
    }
}
