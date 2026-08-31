package com.vdev.mcp_oracle.application.port.in;

/**
 * Inbound port for removing a registered LLM provider profile.
 */
public interface RemoveLlmProviderUseCase {

    void removeLlmProvider(String providerId);
}
