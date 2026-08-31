package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;

import java.util.List;

/**
 * Inbound port for listing all registered LLM provider profiles.
 */
public interface ListLlmProvidersUseCase {

    List<LlmProviderProfile> listLlmProviders();
}
