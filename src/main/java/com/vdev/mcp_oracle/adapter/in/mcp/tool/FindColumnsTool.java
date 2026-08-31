package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.FindColumnsRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.FindColumnsResponse;
import com.vdev.mcp_oracle.application.port.in.FindColumnsUseCase;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * MCP adapter for the {@code find_columns} tool (contracts/find_columns.md).
 */
@Component
public class FindColumnsTool {

    private final FindColumnsUseCase findColumnsUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public FindColumnsTool(FindColumnsUseCase findColumnsUseCase, ExceptionToErrorMapper errorMapper) {
        this.findColumnsUseCase = findColumnsUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "Find all authorized tables that contain a specific column name (case-insensitive)")
    public FindColumnsResponse findColumns(FindColumnsRequest request) {
        try {
            if (request == null || request.columnName() == null || request.columnName().strip().isEmpty()) {
                throw new InvalidToolInputException("columnName", "Column name must be non-blank");
            }

            List<TableInfo> tables = findColumnsUseCase.findColumns(request.connectionId(), request.columnName());
            return FindColumnsResponse.success(tables);
        } catch (Exception e) {
            return FindColumnsResponse.failure(errorMapper.map(e));
        }
    }
}
