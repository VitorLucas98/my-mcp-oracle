package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.RegisterConnectionRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.RegisterConnectionResponse;
import com.vdev.mcp_oracle.application.port.in.RegisterConnectionUseCase;
import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.ConnectionSummary;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class RegisterConnectionTool {

    private final RegisterConnectionUseCase registerConnectionUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public RegisterConnectionTool(RegisterConnectionUseCase registerConnectionUseCase,
                                  ExceptionToErrorMapper errorMapper) {
        this.registerConnectionUseCase = registerConnectionUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "Register a new Oracle database connection profile without storing unverified pools as active")
    public RegisterConnectionResponse registerConnection(RegisterConnectionRequest request) {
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
            Secret secret = Secret.of(request.password());
            ConnectionSummary summary = registerConnectionUseCase.registerConnection(profile, secret);
            return RegisterConnectionResponse.success(summary);
        } catch (Exception e) {
            return RegisterConnectionResponse.failure(errorMapper.map(e));
        }
    }
}
