package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.lang.Nullable;

/**
 * Request contract for registering or updating (upsert) an LLM provider profile.
 */
public record RegisterLlmProviderRequest(
    @JsonPropertyDescription("Unique profile identifier matching ^[a-zA-Z0-9_-]{1,64}$. Resubmit with the same id to update.")
    String id,

    @JsonPropertyDescription("Human-readable display name")
    String name,

    @JsonPropertyDescription("Provider type: OPENAI, ANTHROPIC, GEMINI, OLLAMA, or OPENAI_COMPATIBLE")
    String providerType,

    @JsonPropertyDescription("Provider-specific model identifier")
    String model,

    @Nullable
    @JsonPropertyDescription("Custom endpoint URL. Required for OLLAMA and OPENAI_COMPATIBLE; optional otherwise")
    String baseUrl,

    @Nullable
    @JsonPropertyDescription("API key. Required for OPENAI, ANTHROPIC, GEMINI, OPENAI_COMPATIBLE; optional for OLLAMA. Never echoed back.")
    String apiKey,

    @Nullable
    @JsonPropertyDescription("Sampling temperature. Omit to use the provider's own default")
    Double temperature,

    @Nullable
    @JsonPropertyDescription("Maximum tokens. Omit to use the provider's own default")
    Integer maxTokens
) {}
