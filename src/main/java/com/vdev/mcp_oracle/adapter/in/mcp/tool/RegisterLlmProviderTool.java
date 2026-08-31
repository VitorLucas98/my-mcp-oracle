package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.RegisterLlmProviderRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.RegisterLlmProviderResponse;
import com.vdev.mcp_oracle.application.port.in.RegisterLlmProviderUseCase;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class RegisterLlmProviderTool {

    private final RegisterLlmProviderUseCase registerLlmProviderUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public RegisterLlmProviderTool(RegisterLlmProviderUseCase registerLlmProviderUseCase,
                                   ExceptionToErrorMapper errorMapper) {
        this.registerLlmProviderUseCase = registerLlmProviderUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "Register or update (upsert) an LLM provider profile, decoupled from Oracle database tools")
    public RegisterLlmProviderResponse registerLlmProvider(RegisterLlmProviderRequest request) {
        try {
            LlmProviderProfile profile = new LlmProviderProfile(
                    request.id(),
                    request.name(),
                    LlmProviderToolSupport.parseProviderType(request.providerType()),
                    request.model(),
                    request.baseUrl(),
                    request.temperature(),
                    request.maxTokens()
            );
            Secret apiKey = Secret.of(request.apiKey());
            LlmProviderProfile registered = registerLlmProviderUseCase.registerLlmProvider(profile, apiKey);
            return RegisterLlmProviderResponse.success(registered);
        } catch (Exception e) {
            return RegisterLlmProviderResponse.failure(errorMapper.map(e));
        }
    }
}
