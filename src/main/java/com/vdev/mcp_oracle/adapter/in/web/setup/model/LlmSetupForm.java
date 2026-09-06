package com.vdev.mcp_oracle.adapter.in.web.setup.model;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmProviderType;
import com.vdev.mcp_oracle.domain.model.Secret;
import jakarta.validation.constraints.NotNull;

/**
 * Backing form bean for Step 2 of the setup wizard (LLM Provider Configuration).
 */
public class LlmSetupForm {

    @NotNull(message = "Provider type is required")
    private LlmProviderType providerType = LlmProviderType.OPENAI;

    private String apiKey;

    private String baseUrl;

    private String modelName;

    private String organizationId;

    public LlmSetupForm() {
    }

    public static LlmSetupForm fromDomainProfile(LlmProviderProfile profile) {
        LlmSetupForm form = new LlmSetupForm();
        if (profile != null) {
            form.setProviderType(profile.providerType());
            form.setBaseUrl(profile.baseUrl());
            form.setModelName(profile.model());
            // API key is deliberately not populated back for security
        }
        return form;
    }

    public LlmProviderProfile toDomainProfile(String profileId) {
        String resolvedId = (profileId != null && !profileId.isBlank()) ? profileId : "llm-default";
        String resolvedName = providerType != null ? providerType.getDisplayName() : "LLM Provider";
        String resolvedModel = (modelName != null && !modelName.isBlank()) ? modelName.trim() : null;
        String resolvedBaseUrl = (baseUrl != null && !baseUrl.isBlank()) ? baseUrl.trim() : null;

        return new LlmProviderProfile(
                resolvedId,
                resolvedName,
                providerType,
                resolvedModel,
                resolvedBaseUrl,
                null,
                null
        );
    }

    public Secret toSecretApiKey(Secret existingApiKey) {
        if (apiKey != null && !apiKey.isBlank()) {
            return Secret.of(apiKey.trim());
        }
        return existingApiKey;
    }

    public LlmProviderType getProviderType() {
        return providerType;
    }

    public void setProviderType(LlmProviderType providerType) {
        this.providerType = providerType;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(String organizationId) {
        this.organizationId = organizationId;
    }
}
