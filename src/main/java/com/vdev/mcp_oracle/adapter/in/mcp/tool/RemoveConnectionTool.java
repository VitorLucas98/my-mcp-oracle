package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.RemoveConnectionRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.RemoveConnectionResponse;
import com.vdev.mcp_oracle.application.port.in.RemoveConnectionUseCase;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class RemoveConnectionTool {

    private final RemoveConnectionUseCase removeConnectionUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public RemoveConnectionTool(RemoveConnectionUseCase removeConnectionUseCase,
                                ExceptionToErrorMapper errorMapper) {
        this.removeConnectionUseCase = removeConnectionUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "Remove an Oracle database connection profile and close its connection pool")
    public RemoveConnectionResponse removeConnection(RemoveConnectionRequest request) {
        try {
            removeConnectionUseCase.removeConnection(request.id());
            return RemoveConnectionResponse.success(request.id());
        } catch (Exception e) {
            return RemoveConnectionResponse.failure(errorMapper.map(e));
        }
    }
}
