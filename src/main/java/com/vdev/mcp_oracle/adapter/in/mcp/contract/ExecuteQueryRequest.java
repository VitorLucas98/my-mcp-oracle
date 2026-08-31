package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.lang.Nullable;

/**
 * Request payload for executing a single read-only SQL statement.
 */
public record ExecuteQueryRequest(
    @JsonPropertyDescription("A single SQL statement, intended to be a read-only SELECT. Subject to the full validation pipeline before any authorization or execution step runs.")
    String sql,

    @Nullable
    @JsonPropertyDescription("Selects which registered Oracle connection profile this call targets. When omitted, uses the active connection.")
    String connectionId
) {
    public ExecuteQueryRequest(String sql) {
        this(sql, null);
    }
}
