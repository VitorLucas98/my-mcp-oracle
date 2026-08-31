package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.lang.Nullable;

/**
 * MCP tool input contract for {@code find_columns} (contracts/find_columns.md).
 *
 * @param columnName   Column name to search for, matched case-insensitively.
 *                     Must be non-blank; blank/missing results in {@code INVALID_INPUT}.
 * @param connectionId Selects which registered Oracle connection profile this call targets.
 */
public record FindColumnsRequest(
    @JsonPropertyDescription("Column name to search for, matched case-insensitively.")
    String columnName,

    @Nullable
    @JsonPropertyDescription("Selects which registered Oracle connection profile this call targets. When omitted, uses the active connection.")
    String connectionId
) {
    public FindColumnsRequest(String columnName) {
        this(columnName, null);
    }
}
