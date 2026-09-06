package com.vdev.mcp_oracle.application.port.in.setup;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.Secret;

/**
 * Inbound port for persisting LLM provider configuration and advancing wizard state.
 */
public interface SaveLlmProviderUseCase {

    void saveLlmProvider(LlmProviderProfile profile, Secret apiKey);

    default void saveLlmProvider(LlmProviderProfile profile) {
        saveLlmProvider(profile, null);
    }
}
