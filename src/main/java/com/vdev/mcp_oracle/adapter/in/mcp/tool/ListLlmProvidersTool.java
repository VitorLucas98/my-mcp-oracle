package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.adapter.in.mcp.contract.ListLlmProvidersResponse;
import com.vdev.mcp_oracle.application.port.in.ListLlmProvidersUseCase;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class ListLlmProvidersTool {

    private final ListLlmProvidersUseCase listLlmProvidersUseCase;

    public ListLlmProvidersTool(ListLlmProvidersUseCase listLlmProvidersUseCase) {
        this.listLlmProvidersUseCase = listLlmProvidersUseCase;
    }

    @Tool(description = "List all registered LLM provider profiles, never including API keys")
    public ListLlmProvidersResponse listLlmProviders() {
        return ListLlmProvidersResponse.of(listLlmProvidersUseCase.listLlmProviders());
    }
}
