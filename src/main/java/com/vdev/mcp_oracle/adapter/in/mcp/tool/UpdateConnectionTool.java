package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.UpdateConnectionRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.UpdateConnectionResponse;
import com.vdev.mcp_oracle.application.port.in.UpdateConnectionUseCase;
import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.ConnectionSummary;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class UpdateConnectionTool {

    private final UpdateConnectionUseCase updateConnectionUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public UpdateConnectionTool(UpdateConnectionUseCase updateConnectionUseCase,
                                ExceptionToErrorMapper errorMapper) {
        this.updateConnectionUseCase = updateConnectionUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "Update an existing Oracle database connection profile and evict its existing connection pool")
    public UpdateConnectionResponse updateConnection(UpdateConnectionRequest request) {
        try {
            ConnectionProfile profile = new ConnectionProfile(
                    request.id(),
                    request.name(),
                    request.host(),
                    request.port(),
                    request.serviceName(),
                    request.sid(),
                    request.connectionUrl(),
                    request.username(),
                    request.schema(),
                    request.connectionProperties()
            );
            Secret secret = request.password() != null ? Secret.of(request.password()) : null;
            ConnectionSummary summary = updateConnectionUseCase.updateConnection(profile, secret);
            return UpdateConnectionResponse.success(summary);
        } catch (Exception e) {
            return UpdateConnectionResponse.failure(errorMapper.map(e));
        }
    }
}
