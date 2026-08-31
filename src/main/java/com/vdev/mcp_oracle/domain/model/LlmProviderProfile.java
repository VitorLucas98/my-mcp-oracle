package com.vdev.mcp_oracle.domain.model;

/**
 * Represents the configuration for one AI language model provider.
 * <p>
 * Structurally carries no API key (handled separately via {@link Secret}).
 */
public record LlmProviderProfile(
    String id,
    String name,
    LlmProviderType providerType,
    String model,
    String baseUrl,
    Double temperature,
    Integer maxTokens
) {}
