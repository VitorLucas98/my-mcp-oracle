package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when a referenced schema is not present in the configured
 * allowed-schemas list (FR-010, FR-021). Maps to the {@code UNAUTHORIZED_SCHEMA}
 * error code (contracts/errors.md). Carries the offending schema for
 * server-side logging only — never echoed verbatim in a client-facing error
 * message.
 */
public class UnauthorizedSchemaException extends RuntimeException {

    private final String schema;

    public UnauthorizedSchemaException(String schema) {
        super("Schema not authorized: " + schema);
        this.schema = schema;
    }

    public String schema() {
        return schema;
    }
}
