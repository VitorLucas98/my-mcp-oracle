package com.vdev.mcp_oracle.domain.exception;

/**
 * Thrown when a referenced table is on the denied-tables list, or a
 * {@code describe_table}/{@code find_columns} target is not authorized
 * (FR-010, FR-022, FR-023). Maps to the {@code UNAUTHORIZED_TABLE} error code
 * (contracts/errors.md). Carries the offending schema/table for server-side
 * logging only — never echoed verbatim in a client-facing error message.
 */
public class UnauthorizedTableException extends RuntimeException {

    private final String schema;
    private final String table;

    public UnauthorizedTableException(String schema, String table) {
        super("Table not authorized: " + schema + "." + table);
        this.schema = schema;
        this.table = table;
    }

    public String schema() {
        return schema;
    }

    public String table() {
        return table;
    }
}
