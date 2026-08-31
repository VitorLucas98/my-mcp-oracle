package com.vdev.mcp_oracle.application.port.out;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;

/**
 * Output port for executing a connectivity probe against a configured LLM
 * provider. The bean implementing this port dispatches by
 * {@link LlmProviderProfile#providerType()} to the appropriate adapter.
 */
public interface LlmConnectivityPort {

    LlmTestOutcome test(LlmProviderProfile profile, Secret apiKey);
}
