package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.domain.model.ColumnMetadata;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

import java.util.List;

/**
 * Response payload containing structural details of a table, or error details.
 */
public record DescribeTableResponse(
    String schema,
    String tableName,
    List<ColumnMetadata> columns,
    ErrorResponse error
) {
    public static DescribeTableResponse success(String schema, String tableName, List<ColumnMetadata> columns) {
        return new DescribeTableResponse(schema, tableName, columns, null);
    }

    public static DescribeTableResponse failure(ErrorResponse error) {
        return new DescribeTableResponse(null, null, null, error);
    }
}
