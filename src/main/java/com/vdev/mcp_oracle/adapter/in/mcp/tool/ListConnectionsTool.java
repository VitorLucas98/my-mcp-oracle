package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.ListConnectionsResponse;
import com.vdev.mcp_oracle.application.port.in.ListConnectionsUseCase;
import com.vdev.mcp_oracle.domain.model.ConnectionSummary;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ListConnectionsTool {

    private final ListConnectionsUseCase listConnectionsUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public ListConnectionsTool(ListConnectionsUseCase listConnectionsUseCase,
                               ExceptionToErrorMapper errorMapper) {
        this.listConnectionsUseCase = listConnectionsUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "List all registered Oracle database connection profiles and their runtime status")
    public ListConnectionsResponse listConnections() {
        try {
            List<ConnectionSummary> summaries = listConnectionsUseCase.listConnections();
            return ListConnectionsResponse.success(summaries);
        } catch (Exception e) {
            return ListConnectionsResponse.failure(errorMapper.map(e));
        }
    }
}
