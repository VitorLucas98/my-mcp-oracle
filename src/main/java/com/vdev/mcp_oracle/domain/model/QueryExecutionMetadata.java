package com.vdev.mcp_oracle.domain.model;

/**
 * Execution-facing facts about a completed query, separate from the row data
 * itself — feeds both the MCP response's informational fields and the audit trail.
 */
public record QueryExecutionMetadata(
    int rowCount,
    boolean resultLimited,
    long executionTimeMillis
) {}
