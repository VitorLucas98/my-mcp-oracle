package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

/**
 * Response contract for register/update LLM provider tool. Mirrors the
 * request, minus {@code apiKey} (FR-008).
 */
public record RegisterLlmProviderResponse(
    String id,
    String name,
    String providerType,
    String model,
    String baseUrl,
    Double temperature,
    Integer maxTokens,
    ErrorResponse error
) {
    public static RegisterLlmProviderResponse success(LlmProviderProfile profile) {
        return new RegisterLlmProviderResponse(
            profile.id(),
            profile.name(),
            profile.providerType().name(),
            profile.model(),
            profile.baseUrl(),
            profile.temperature(),
            profile.maxTokens(),
            null
        );
    }

    public static RegisterLlmProviderResponse failure(ErrorResponse error) {
        return new RegisterLlmProviderResponse(null, null, null, null, null, null, null, error);
    }
}
