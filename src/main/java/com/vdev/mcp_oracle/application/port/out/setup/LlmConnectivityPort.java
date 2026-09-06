package com.vdev.mcp_oracle.application.port.out.setup;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;

/**
 * Outbound port for performing isolated LLM provider connectivity validation.
 */
public interface LlmConnectivityPort {

    LlmTestOutcome testConnectivity(LlmProviderProfile profile, Secret apiKey);
}
