package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.ListTablesRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ListTablesResponse;
import com.vdev.mcp_oracle.application.port.in.ListTablesUseCase;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ListTablesTool {

    private final ListTablesUseCase listTablesUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public ListTablesTool(ListTablesUseCase listTablesUseCase, ExceptionToErrorMapper errorMapper) {
        this.listTablesUseCase = listTablesUseCase;
        this.errorMapper = errorMapper;
    }

    public ListTablesResponse listTables() {
        return listTables(null);
    }

    @Tool(description = "List all database tables available for querying")
    public ListTablesResponse listTables(ListTablesRequest request) {
        try {
            String connectionId = request != null ? request.connectionId() : null;
            List<TableInfo> tables = listTablesUseCase.listTables(connectionId);
            return ListTablesResponse.success(tables);
        } catch (Exception e) {
            return ListTablesResponse.failure(errorMapper.map(e));
        }
    }
}
