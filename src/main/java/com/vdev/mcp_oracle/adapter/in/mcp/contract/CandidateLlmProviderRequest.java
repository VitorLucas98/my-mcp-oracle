package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.lang.Nullable;

/**
 * Candidate LLM provider parameters for ad-hoc connectivity testing, without
 * registering them. Same fields as {@link RegisterLlmProviderRequest} minus
 * {@code id}/{@code name}.
 */
public record CandidateLlmProviderRequest(
    @JsonPropertyDescription("Provider type: OPENAI, ANTHROPIC, GEMINI, OLLAMA, or OPENAI_COMPATIBLE")
    String providerType,

    @JsonPropertyDescription("Provider-specific model identifier")
    String model,

    @Nullable
    @JsonPropertyDescription("Custom endpoint URL. Required for OLLAMA and OPENAI_COMPATIBLE; optional otherwise")
    String baseUrl,

    @Nullable
    @JsonPropertyDescription("API key. Required for OPENAI, ANTHROPIC, GEMINI, OPENAI_COMPATIBLE; optional for OLLAMA. Never stored.")
    String apiKey,

    @Nullable
    @JsonPropertyDescription("Sampling temperature. Omit to use the provider's own default")
    Double temperature,

    @Nullable
    @JsonPropertyDescription("Maximum tokens. Omit to use the provider's own default")
    Integer maxTokens
) {}
