package com.vdev.mcp_oracle.application.port.out;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.Secret;

import java.util.List;
import java.util.Optional;

/**
 * Output port for managing the in-memory registry of LLM provider profiles.
 * Uses domain-safe types only (no Spring AI or HTTP client types).
 */
public interface LlmProviderManagementPort {

    LlmProviderProfile register(LlmProviderProfile profile, Secret apiKey);

    void remove(String providerId);

    List<LlmProviderProfile> list();

    Optional<LlmProviderProfile> getProfile(String providerId);

    Optional<Secret> getApiKey(String providerId);

    boolean exists(String providerId);
}
