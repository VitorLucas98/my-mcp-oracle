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
 *
 * <p>Translation (adapter boundary, contracts/find_columns.md §Translation notes):
 * <ul>
 *   <li>{@code FindColumnsRequest.columnName} → {@link FindColumnsUseCase#findColumns(String)}</li>
 *   <li>{@code List<TableInfo>} (already AccessPolicy-filtered) → {@code FindColumnsResponse.tables}</li>
 * </ul>
 *
 * <p>Error mapping follows {@code errors.md}: {@code INVALID_INPUT} for blank
 * {@code columnName}, {@code DATABASE_ERROR} for infrastructure failures.
 * {@code UNAUTHORIZED_*} is never surfaced — unauthorized matches are silently
 * excluded rather than rejected (contracts/find_columns.md §Error output).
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

            List<TableInfo> tables = findColumnsUseCase.findColumns(request.columnName());
            return FindColumnsResponse.success(tables);
        } catch (Exception e) {
            return FindColumnsResponse.failure(errorMapper.map(e));
        }
    }
}
