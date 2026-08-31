package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.RemoveLlmProviderRequest;
import com.vdev.mcp_oracle.adapter.in.mcp.contract.RemoveLlmProviderResponse;
import com.vdev.mcp_oracle.application.port.in.RemoveLlmProviderUseCase;
import com.vdev.mcp_oracle.infrastructure.exception.ExceptionToErrorMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class RemoveLlmProviderTool {

    private final RemoveLlmProviderUseCase removeLlmProviderUseCase;
    private final ExceptionToErrorMapper errorMapper;

    public RemoveLlmProviderTool(RemoveLlmProviderUseCase removeLlmProviderUseCase,
                                 ExceptionToErrorMapper errorMapper) {
        this.removeLlmProviderUseCase = removeLlmProviderUseCase;
        this.errorMapper = errorMapper;
    }

    @Tool(description = "Remove a registered LLM provider profile")
    public RemoveLlmProviderResponse removeLlmProvider(RemoveLlmProviderRequest request) {
        try {
            removeLlmProviderUseCase.removeLlmProvider(request.id());
            return RemoveLlmProviderResponse.success(request.id());
        } catch (Exception e) {
            return RemoveLlmProviderResponse.failure(errorMapper.map(e));
        }
    }
}
