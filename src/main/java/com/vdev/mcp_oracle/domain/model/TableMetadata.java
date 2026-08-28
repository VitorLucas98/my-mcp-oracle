package com.vdev.mcp_oracle.domain.model;

import java.util.List;

/**
 * The full structural description of one table, as returned by {@code describe_table}.
 * {@code columns} is ordered by {@link ColumnMetadata#ordinalPosition()}.
 */
public record TableMetadata(
    String schema,
    String tableName,
    List<ColumnMetadata> columns
) {}
