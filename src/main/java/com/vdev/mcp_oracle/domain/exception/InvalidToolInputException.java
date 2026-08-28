package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when a tool input fails basic contract validation (missing required
 * field, empty string, malformed identifier) before it reaches SQL or
 * authorization logic (FR-011). Maps to the {@code INVALID_INPUT} error code
 * (contracts/errors.md).
 */
public class InvalidToolInputException extends RuntimeException {

    private final String fieldName;

    public InvalidToolInputException(String fieldName, String reason) {
        super("Invalid value for '" + fieldName + "': " + reason);
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}
