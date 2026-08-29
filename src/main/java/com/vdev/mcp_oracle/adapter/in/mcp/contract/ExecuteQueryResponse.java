package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.domain.model.QueryColumn;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.domain.model.QueryRow;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

import java.util.List;
import java.util.Map;

/**
 * Response payload containing structured query results, or error details.
 */
public record ExecuteQueryResponse(
    List<QueryColumn> columns,
    List<Map<String, Object>> rows,
    Integer rowCount,
    Boolean resultLimited,
    Long executionTimeMillis,
    ErrorResponse error
) {
    public static ExecuteQueryResponse success(QueryResult result) {
        List<Map<String, Object>> rows = result.rows().stream()
                .map(QueryRow::values)
                .toList();
        return new ExecuteQueryResponse(
                result.columns(),
                rows,
                result.metadata().rowCount(),
                result.metadata().resultLimited(),
                result.metadata().executionTimeMillis(),
                null
        );
    }

    public static ExecuteQueryResponse failure(ErrorResponse error) {
        return new ExecuteQueryResponse(null, null, null, null, null, error);
    }
}
