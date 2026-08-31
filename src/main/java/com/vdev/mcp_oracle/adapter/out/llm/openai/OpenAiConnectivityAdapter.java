package com.vdev.mcp_oracle.adapter.out.llm.openai;

import com.openai.client.OpenAIClient;
import com.openai.errors.OpenAIException;
import com.openai.models.models.Model;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import io.micrometer.observation.ObservationRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.openai.setup.OpenAiSetup;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * Connectivity adapter for {@code OPENAI} and {@code OPENAI_COMPATIBLE} provider
 * profiles, using the OpenAI Java SDK client built programmatically per profile
 * via {@link OpenAiSetup} (research.md §8) rather than Spring AI's autoconfigured,
 * single-static-config {@code ChatModel} bean.
 * <p>
 * Not itself an {@code LlmConnectivityPort} bean — {@code LlmProviderFactory} is
 * the single dispatched port implementation and delegates here by provider type.
 */
@Component
public class OpenAiConnectivityAdapter {

    private static final Logger log = LoggerFactory.getLogger(OpenAiConnectivityAdapter.class);
    private static final Duration PROBE_TIMEOUT = Duration.ofSeconds(10);
    private static final String ERROR_TYPE_CONNECTION_FAILED = "LLM_CONNECTION_FAILED";

    public LlmTestOutcome test(LlmProviderProfile profile, Secret apiKey) {
        try {
            String resolvedApiKey = (apiKey != null && !apiKey.isEmpty()) ? new String(apiKey.reveal()) : null;

            OpenAIClient client = OpenAiSetup.setupSyncClient(
                    profile.baseUrl(),
                    resolvedApiKey,
                    null,
                    null,
                    null,
                    null,
                    false,
                    false,
                    profile.model(),
                    PROBE_TIMEOUT,
                    0,
                    null,
                    null,
                    ObservationRegistry.NOOP,
                    null,
                    List.of());

            Model resolvedModel = client.models().retrieve(profile.model());
            return new LlmTestOutcome(true, resolvedModel.id(), null);
        } catch (OpenAIException ex) {
            log.warn("OpenAI connectivity probe failed for provider '{}': {}", profile.id(), ex.getMessage());
            return new LlmTestOutcome(false, null, ERROR_TYPE_CONNECTION_FAILED);
        } catch (Exception ex) {
            log.warn("Unexpected error during OpenAI connectivity probe for provider '{}'", profile.id(), ex);
            return new LlmTestOutcome(false, null, ERROR_TYPE_CONNECTION_FAILED);
        }
    }
}
