package com.vdev.mcp_oracle.adapter.in.mcp.contract;

/**
 * MCP tool input contract for {@code find_columns} (contracts/find_columns.md).
 *
 * @param columnName  Column name to search for, matched case-insensitively.
 *                    Must be non-blank; blank/missing results in {@code INVALID_INPUT}.
 */
public record FindColumnsRequest(
        String columnName
) {}
