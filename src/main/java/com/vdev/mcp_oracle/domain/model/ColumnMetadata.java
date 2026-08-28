package com.vdev.mcp_oracle.domain.model;

/**
 * Structural description of one column of a real, persisted table (used by {@code describe_table}).
 */
public record ColumnMetadata(
    String name,
    String dataType,
    Integer size,
    boolean nullable,
    int ordinalPosition
) {}
