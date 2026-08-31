package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.Secret;

/**
 * Inbound port for registering or updating (upsert) an LLM provider profile.
 */
public interface RegisterLlmProviderUseCase {

    LlmProviderProfile registerLlmProvider(LlmProviderProfile profile, Secret apiKey);
}
