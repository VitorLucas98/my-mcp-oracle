package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;

/**
 * Inbound port for testing connectivity against a registered LLM provider
 * profile or an ad-hoc candidate configuration.
 */
public interface TestLlmProviderUseCase {

    LlmTestOutcome testRegisteredLlmProvider(String providerId);

    LlmTestOutcome testCandidateLlmProvider(LlmProviderProfile profile, Secret apiKey);
}
