package com.vdev.mcp_oracle.domain.model;

/**
 * The kind of LLM provider an {@link LlmProviderProfile} configures.
 * <p>
 * All five values are fully supported for configuration; only {@code OPENAI},
 * {@code OPENAI_COMPATIBLE}, and {@code OLLAMA} have a live connectivity
 * probe implementation in this iteration.
 */
public enum LlmProviderType {
    OPENAI,
    ANTHROPIC,
    GEMINI,
    OLLAMA,
    OPENAI_COMPATIBLE
}
