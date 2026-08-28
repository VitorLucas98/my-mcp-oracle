package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown for any Oracle-side failure other than a timeout — connectivity,
 * syntax the database itself rejects post-validation, etc. Maps to the
 * {@code DATABASE_ERROR} error code (contracts/errors.md). The original
 * {@code SQLException} detail is preserved as the cause for server-side
 * logging only — it MUST NOT be forwarded verbatim to a client (FR-025,
 * FR-026).
 */
public class OracleQueryException extends RuntimeException {

    public OracleQueryException(String message, Throwable cause) {
        super(message, cause);
    }
}
