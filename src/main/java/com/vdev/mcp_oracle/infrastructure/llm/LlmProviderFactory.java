package com.vdev.mcp_oracle.infrastructure.llm;

import com.vdev.mcp_oracle.adapter.out.llm.ollama.OllamaConnectivityAdapter;
import com.vdev.mcp_oracle.adapter.out.llm.openai.OpenAiConnectivityAdapter;
import com.vdev.mcp_oracle.application.port.out.LlmConnectivityPort;
import com.vdev.mcp_oracle.domain.exception.LlmProviderNotFoundException;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import org.springframework.stereotype.Component;

/**
 * Dispatches connectivity checks to the {@link LlmConnectivityPort} adapter
 * registered for a profile's {@code providerType} (research.md §9).
 * <p>
 * {@code ANTHROPIC} and {@code GEMINI} have no live adapter in this iteration:
 * a profile of either type can be registered, listed, and removed normally,
 * but testing it raises {@link LlmProviderNotFoundException} rather than a
 * fabricated success.
 */
@Component
public class LlmProviderFactory implements LlmConnectivityPort {

    private final OpenAiConnectivityAdapter openAiConnectivityAdapter;
    private final OllamaConnectivityAdapter ollamaConnectivityAdapter;

    public LlmProviderFactory(OpenAiConnectivityAdapter openAiConnectivityAdapter,
                               OllamaConnectivityAdapter ollamaConnectivityAdapter) {
        this.openAiConnectivityAdapter = openAiConnectivityAdapter;
        this.ollamaConnectivityAdapter = ollamaConnectivityAdapter;
    }

    @Override
    public LlmTestOutcome test(LlmProviderProfile profile, Secret apiKey) {
        return switch (profile.providerType()) {
            case OPENAI, OPENAI_COMPATIBLE -> openAiConnectivityAdapter.test(profile, apiKey);
            case OLLAMA -> ollamaConnectivityAdapter.test(profile, apiKey);
            case ANTHROPIC, GEMINI, GOOGLE_GEMINI -> throw new LlmProviderNotFoundException(profile.id(),
                    "No connectivity check is available yet for provider type " + profile.providerType()
                            + ". The profile was registered successfully and can be used once support is added.");
        };
    }
}
