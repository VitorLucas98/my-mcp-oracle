package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Request contract for list tables tool.
 */
public record ListTablesRequest(
    @JsonPropertyDescription("Selects which registered Oracle connection profile this call targets. When omitted, uses the active connection.")
    String connectionId
) {}
