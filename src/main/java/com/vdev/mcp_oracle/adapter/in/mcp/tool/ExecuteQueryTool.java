package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ExecuteQueryResponse;
import com.vdev.mcp_oracle.application.port.in.ExecuteQueryUseCase;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.model.Query;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class ExecuteQueryTool {

    private final ExecuteQueryUseCase executeQueryUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public ExecuteQueryTool(ExecuteQueryUseCase executeQueryUseCase, ExceptionToErrorMapper errorMapper) {
        this.executeQueryUseCase = executeQueryUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "Execute a single read-only SELECT statement against the Oracle database and return its columns, rows, and row count")
    public ExecuteQueryResponse executeQuery(ExecuteQueryRequest request) {
        try {
            if (request == null || request.sql() == null || request.sql().isBlank()) {
                throw new InvalidToolInputException("sql", "SQL statement must be non-blank");
            }

            QueryResult result = executeQueryUseCase.execute(new Query(request.sql()), request.connectionId());
            return ExecuteQueryResponse.success(result);
        } catch (Exception e) {
            return ExecuteQueryResponse.failure(errorMapper.map(e));
        }
    }
}
