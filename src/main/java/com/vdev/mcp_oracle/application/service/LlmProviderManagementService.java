package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.in.ListLlmProvidersUseCase;
import com.vdev.mcp_oracle.application.port.in.RegisterLlmProviderUseCase;
import com.vdev.mcp_oracle.application.port.in.RemoveLlmProviderUseCase;
import com.vdev.mcp_oracle.application.port.in.TestLlmProviderUseCase;
import com.vdev.mcp_oracle.application.port.out.LlmConnectivityPort;
import com.vdev.mcp_oracle.application.port.out.LlmProviderManagementPort;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.exception.LlmConfigurationException;
import com.vdev.mcp_oracle.domain.exception.LlmProviderNotFoundException;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmProviderType;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Application service implementing LLM provider profile management and
 * connectivity-test validation. Oracle database tools do not depend on this
 * service or its port implementations (ADR005): an unconfigured or failing
 * LLM provider never affects Oracle tool availability.
 */
@Service
public class LlmProviderManagementService implements
        RegisterLlmProviderUseCase,
        ListLlmProvidersUseCase,
        RemoveLlmProviderUseCase,
        TestLlmProviderUseCase {

    private static final Pattern ID_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{1,64}$");

    private final LlmProviderManagementPort llmProviderManagementPort;
    private final LlmConnectivityPort llmConnectivityPort;

    public LlmProviderManagementService(LlmProviderManagementPort llmProviderManagementPort,
                                         LlmConnectivityPort llmConnectivityPort) {
        this.llmProviderManagementPort = llmProviderManagementPort;
        this.llmConnectivityPort = llmConnectivityPort;
    }

    @Override
    public LlmProviderProfile registerLlmProvider(LlmProviderProfile profile, Secret apiKey) {
        validateRegistrationProfile(profile);
        validateApiKeyRequirement(profile, apiKey);
        return llmProviderManagementPort.register(profile, apiKey);
    }

    @Override
    public List<LlmProviderProfile> listLlmProviders() {
        return llmProviderManagementPort.list();
    }

    @Override
    public void removeLlmProvider(String providerId) {
        validateIdentifier(providerId);
        if (!llmProviderManagementPort.exists(providerId)) {
            throw new LlmProviderNotFoundException(providerId, "LLM provider not found: " + providerId);
        }
        llmProviderManagementPort.remove(providerId);
    }

    @Override
    public LlmTestOutcome testRegisteredLlmProvider(String providerId) {
        validateIdentifier(providerId);
        LlmProviderProfile profile = llmProviderManagementPort.getProfile(providerId)
                .orElseThrow(() -> new LlmProviderNotFoundException(providerId, "LLM provider not found: " + providerId));
        Secret apiKey = llmProviderManagementPort.getApiKey(providerId).orElse(null);
        return llmConnectivityPort.test(profile, apiKey);
    }

    @Override
    public LlmTestOutcome testCandidateLlmProvider(LlmProviderProfile profile, Secret apiKey) {
        validateCandidateProfile(profile);
        validateApiKeyRequirement(profile, apiKey);
        return llmConnectivityPort.test(profile, apiKey);
    }

    private void validateRegistrationProfile(LlmProviderProfile profile) {
        if (profile == null) {
            throw new InvalidToolInputException("profile", "must not be null");
        }
        validateIdentifier(profile.id());
        validateRequiredNonBlank("name", profile.name());
        validateRequiredNonBlank("model", profile.model());
        validateProviderType(profile.providerType());
        validateBaseUrlRequirement(profile);
    }

    private void validateCandidateProfile(LlmProviderProfile profile) {
        if (profile == null) {
            throw new InvalidToolInputException("candidate", "must not be null");
        }
        validateRequiredNonBlank("model", profile.model());
        validateProviderType(profile.providerType());
        validateBaseUrlRequirement(profile);
    }

    private void validateProviderType(LlmProviderType providerType) {
        if (providerType == null) {
            throw new InvalidToolInputException("providerType", "must not be null");
        }
    }

    private void validateBaseUrlRequirement(LlmProviderProfile profile) {
        boolean baseUrlRequired = profile.providerType() == LlmProviderType.OLLAMA
                || profile.providerType() == LlmProviderType.OPENAI_COMPATIBLE;
        boolean hasBaseUrl = profile.baseUrl() != null && !profile.baseUrl().isBlank();
        if (baseUrlRequired && !hasBaseUrl) {
            throw new LlmConfigurationException("baseUrl", "is required for provider type " + profile.providerType());
        }
    }

    private void validateApiKeyRequirement(LlmProviderProfile profile, Secret apiKey) {
        boolean apiKeyRequired = profile.providerType() != LlmProviderType.OLLAMA;
        boolean hasApiKey = apiKey != null && !apiKey.isEmpty();
        if (apiKeyRequired && !hasApiKey) {
            throw new LlmConfigurationException("apiKey", "is required for provider type " + profile.providerType());
        }
    }

    private void validateIdentifier(String id) {
        if (id == null || id.isBlank()) {
            throw new InvalidToolInputException("id", "must not be blank");
        }
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new InvalidToolInputException("id", "must match ^[a-zA-Z0-9_-]{1,64}$");
        }
    }

    private void validateRequiredNonBlank(String fieldName, String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidToolInputException(fieldName, "must not be blank");
        }
    }
}
