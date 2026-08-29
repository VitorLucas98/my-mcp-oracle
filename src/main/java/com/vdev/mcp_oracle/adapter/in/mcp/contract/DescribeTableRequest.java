package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import org.springframework.lang.Nullable;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Request payload for describing a table structure.
 */
public record DescribeTableRequest(
    @Nullable
    @JsonPropertyDescription("Oracle schema/owner. When omitted, the table is resolved across all allowed schemas.")
    String schema,

    @JsonPropertyDescription("Table name, matched case-insensitively.")
    String table
) {}
