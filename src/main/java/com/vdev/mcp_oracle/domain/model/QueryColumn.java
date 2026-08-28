package com.vdev.mcp_oracle.domain.model;

/**
 * Structural description of one column in a query result set (distinct from
 * {@link ColumnMetadata}, which describes a persisted table's column —
 * {@code QueryColumn} describes a column of an arbitrary, possibly computed,
 * SELECT result).
 */
public record QueryColumn(
    String name,
    String dataType
) {}
