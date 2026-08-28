package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when SQL parses successfully but is not a read-only {@code SELECT} —
 * a DML/DDL/PL-SQL/administrative or multi-statement command (INSERT, UPDATE,
 * DELETE, MERGE, DROP, ALTER, TRUNCATE, CREATE, GRANT, REVOKE, COMMIT,
 * ROLLBACK, EXECUTE, CALL, or a PL/SQL block). Maps to the
 * {@code UNSUPPORTED_SQL_COMMAND} error code (contracts/errors.md).
 *
 * <p>Carries the detected {@code command} keyword so the response can state,
 * per constitution Principle XVI, that the command was received but never
 * executed — without echoing the full submitted SQL text.
 */
public class UnsupportedSqlCommandException extends RuntimeException {

    private final String command;

    public UnsupportedSqlCommandException(String command) {
        super("Unsupported SQL command received but not executed: " + command);
        this.command = command;
    }

    public String command() {
        return command;
    }
}
