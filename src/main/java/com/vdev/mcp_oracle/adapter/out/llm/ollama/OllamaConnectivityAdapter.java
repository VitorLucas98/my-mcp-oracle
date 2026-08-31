package com.vdev.mcp_oracle.adapter.out.llm.ollama;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Connectivity adapter for {@code OLLAMA} provider profiles, using Spring AI's
 * programmatic {@link OllamaApi} builder (research.md §8). Reachability, and
 * that the configured model is present on the target server, are confirmed via
 * a lightweight {@code GET /api/tags} call — never a full generation request.
 * <p>
 * Not itself an {@code LlmConnectivityPort} bean — {@code LlmProviderFactory} is
 * the single dispatched port implementation and delegates here by provider type.
 */
@Component
public class OllamaConnectivityAdapter {

    private static final Logger log = LoggerFactory.getLogger(OllamaConnectivityAdapter.class);
    private static final String ERROR_TYPE_CONNECTION_FAILED = "LLM_CONNECTION_FAILED";

    public LlmTestOutcome test(LlmProviderProfile profile, Secret apiKey) {
        try {
            RestClient.Builder restClientBuilder = RestClient.builder();
            if (apiKey != null && !apiKey.isEmpty()) {
                restClientBuilder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + new String(apiKey.reveal()));
            }

            OllamaApi ollamaApi = OllamaApi.builder()
                    .baseUrl(profile.baseUrl())
                    .restClientBuilder(restClientBuilder)
                    .build();

            OllamaApi.ListModelResponse response = ollamaApi.listModels();
            boolean modelPresent = response.models() != null && response.models().stream()
                    .map(OllamaApi.Model::model)
                    .anyMatch(m -> baseModelName(m).equalsIgnoreCase(baseModelName(profile.model())));

            if (modelPresent) {
                return new LlmTestOutcome(true, profile.model(), null);
            }
            log.warn("Ollama server at '{}' is reachable but does not list model '{}'", profile.baseUrl(), profile.model());
            return new LlmTestOutcome(false, null, ERROR_TYPE_CONNECTION_FAILED);
        } catch (Exception ex) {
            log.warn("Ollama connectivity probe failed for provider '{}': {}", profile.id(), ex.getMessage());
            return new LlmTestOutcome(false, null, ERROR_TYPE_CONNECTION_FAILED);
        }
    }

    private static String baseModelName(String name) {
        if (name == null) {
            return "";
        }
        int idx = name.indexOf(':');
        return idx >= 0 ? name.substring(0, idx) : name;
    }
}
