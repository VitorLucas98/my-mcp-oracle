package com.vdev.mcp_oracle.adapter.in.mcp.tool;

import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.exception.LlmConfigurationException;
import com.vdev.mcp_oracle.domain.model.LlmProviderType;

/**
 * Shared parsing helpers for the LLM provider management tools.
 */
final class LlmProviderToolSupport {

    private LlmProviderToolSupport() {
    }

    /**
     * Missing/blank {@code providerType} is a basic input-contract violation
     * ({@code INVALID_INPUT}); a present-but-unrecognized value is a
     * configuration error ({@code LLM_CONFIGURATION_ERROR}) — contracts/errors.md.
     */
    static LlmProviderType parseProviderType(String providerType) {
        if (providerType == null || providerType.isBlank()) {
            throw new InvalidToolInputException("providerType", "must not be blank");
        }
        try {
            return LlmProviderType.valueOf(providerType.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new LlmConfigurationException("providerType", "must be one of OPENAI, ANTHROPIC, GEMINI, OLLAMA, OPENAI_COMPATIBLE");
        }
    }
}
