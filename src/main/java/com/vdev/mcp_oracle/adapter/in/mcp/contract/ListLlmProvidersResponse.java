package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;

import java.util.List;

/**
 * Response contract for list LLM providers tool. Never fails beyond the
 * generic transport-level MCP error path, so it carries no {@code error} field.
 */
public record ListLlmProvidersResponse(
    List<LlmProviderProfileItem> providers
) {

    public record LlmProviderProfileItem(
        String id,
        String name,
        String providerType,
        String model,
        String baseUrl,
        Double temperature,
        Integer maxTokens
    ) {}

    public static ListLlmProvidersResponse of(List<LlmProviderProfile> profiles) {
        List<LlmProviderProfileItem> items = profiles != null
                ? profiles.stream()
                    .map(p -> new LlmProviderProfileItem(
                            p.id(),
                            p.name(),
                            p.providerType().name(),
                            p.model(),
                            p.baseUrl(),
                            p.temperature(),
                            p.maxTokens()))
                    .toList()
                : List.of();
        return new ListLlmProvidersResponse(items);
    }
}
