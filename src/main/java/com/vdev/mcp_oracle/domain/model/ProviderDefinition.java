package com.vdev.mcp_oracle.domain.model;

import java.util.List;
import java.util.Objects;

/**
 * Metadata definition and capability description for a supported LLM provider.
 */
public record ProviderDefinition(
        LlmProviderType providerType,
        String displayName,
        boolean requiresApiKey,
        boolean requiresBaseUrl,
        boolean requiresModel,
        String defaultBaseUrl,
        List<String> suggestedModels,
        String helperText
) {
    public ProviderDefinition {
        Objects.requireNonNull(providerType, "providerType must not be null");
        Objects.requireNonNull(displayName, "displayName must not be null");
        suggestedModels = suggestedModels != null ? List.copyOf(suggestedModels) : List.of();
    }
}
