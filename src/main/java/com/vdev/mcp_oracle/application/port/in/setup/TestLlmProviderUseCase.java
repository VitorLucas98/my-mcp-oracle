package com.vdev.mcp_oracle.application.port.in.setup;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;

/**
 * Inbound port for testing candidate LLM provider connectivity in the setup wizard.
 */
public interface TestLlmProviderUseCase {

    LlmTestOutcome testLlmProvider(LlmProviderProfile profile, Secret apiKey);

    default LlmTestOutcome testLlmProvider(LlmProviderProfile profile) {
        return testLlmProvider(profile, null);
    }
}
