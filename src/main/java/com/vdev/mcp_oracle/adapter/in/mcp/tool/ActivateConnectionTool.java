package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.ActivateConnectionRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.ActivateConnectionResponse;
import com.vdev.mcp_oracle.application.port.in.ActivateConnectionUseCase;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

/**
 * MCP tool for activating an Oracle connection profile.
 */
@Component
public class ActivateConnectionTool {

    private final ActivateConnectionUseCase activateConnectionUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public ActivateConnectionTool(ActivateConnectionUseCase activateConnectionUseCase,
                                  ExceptionToErrorMapper errorMapper) {
        this.activateConnectionUseCase = activateConnectionUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "Select an active Oracle database connection profile for subsequent operations")
    public ActivateConnectionResponse activateConnection(ActivateConnectionRequest request) {
        try {
            if (request == null || request.id() == null || request.id().isBlank()) {
                throw new InvalidToolInputException("id", "must not be blank");
            }
            activateConnectionUseCase.activateConnection(request.id());
            return ActivateConnectionResponse.success(request.id());
        } catch (Exception e) {
            return ActivateConnectionResponse.failure(errorMapper.map(e));
        }
    }
}
