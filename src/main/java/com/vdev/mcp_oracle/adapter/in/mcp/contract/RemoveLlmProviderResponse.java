package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

/**
 * Response contract for remove LLM provider tool.
 */
public record RemoveLlmProviderResponse(
    String id,
    Boolean removed,
    ErrorResponse error
) {
    public static RemoveLlmProviderResponse success(String id) {
        return new RemoveLlmProviderResponse(id, true, null);
    }

    public static RemoveLlmProviderResponse failure(ErrorResponse error) {
        return new RemoveLlmProviderResponse(null, null, error);
    }
}
