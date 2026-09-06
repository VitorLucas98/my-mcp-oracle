package com.vdev.mcp_oracle.adapter.out.llm;

import com.vdev.mcp_oracle.application.port.out.setup.LlmConnectivityPort;
import com.vdev.mcp_oracle.domain.exception.LlmProviderNotFoundException;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Adapter implementation of {@link LlmConnectivityPort} for the setup wizard,
 * delegating to underlying provider-specific probes with latency tracking and safe error isolation.
 */
@Component("wizardLlmConnectivityAdapter")
public class LlmConnectivityAdapter implements LlmConnectivityPort {

    private static final Logger log = LoggerFactory.getLogger(LlmConnectivityAdapter.class);

    private final com.vdev.mcp_oracle.application.port.out.LlmConnectivityPort providerPort;

    public LlmConnectivityAdapter(com.vdev.mcp_oracle.application.port.out.LlmConnectivityPort providerPort) {
        this.providerPort = Objects.requireNonNull(providerPort, "providerPort must not be null");
    }

    @Override
    public LlmTestOutcome testConnectivity(LlmProviderProfile profile, Secret apiKey) {
        Objects.requireNonNull(profile, "profile must not be null");

        long start = System.currentTimeMillis();
        try {
            LlmTestOutcome result = providerPort.test(profile, apiKey);
            long latencyMs = System.currentTimeMillis() - start;

            if (result.success()) {
                String model = result.modelId() != null ? result.modelId() : profile.model();
                return LlmTestOutcome.of(true, "Successfully connected to " + (model != null ? model : profile.providerType().getDisplayName()), latencyMs);
            } else {
                String error = result.errorType() != null ? result.errorType() : "Connection failed";
                return LlmTestOutcome.of(false, error, latencyMs);
            }
        } catch (LlmProviderNotFoundException e) {
            long latencyMs = System.currentTimeMillis() - start;
            log.warn("LLM provider test unsupported for profile '{}': {}", profile.id(), e.getMessage());
            return LlmTestOutcome.of(false, e.getMessage(), latencyMs);
        } catch (Exception e) {
            long latencyMs = System.currentTimeMillis() - start;
            log.warn("LLM provider connectivity probe failed for profile '{}': {}", profile.id(), e.getMessage());
            return LlmTestOutcome.of(false, "Connection test failed: " + (e.getMessage() != null ? e.getMessage() : "Unknown error"), latencyMs);
        }
    }
}
