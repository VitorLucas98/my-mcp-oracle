package com.vdev.mcp_oracle.application.service.setup;

import com.vdev.mcp_oracle.application.port.in.setup.SaveLlmProviderUseCase;
import com.vdev.mcp_oracle.application.port.in.setup.TestLlmProviderUseCase;
import com.vdev.mcp_oracle.application.port.out.LlmProviderManagementPort;
import com.vdev.mcp_oracle.application.port.out.setup.LlmConnectivityPort;
import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.domain.model.SetupState;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * Service managing LLM provider testing and persistence in the configuration wizard.
 */
@Service
public class LlmSetupService implements SaveLlmProviderUseCase, TestLlmProviderUseCase {

    private final LlmConnectivityPort llmConnectivityPort;
    private final SetupStateRepositoryPort setupStateRepository;
    private final SetupStateService setupStateService;
    private final LlmProviderManagementPort llmProviderManagementPort;

    public LlmSetupService(LlmConnectivityPort llmConnectivityPort,
                           SetupStateRepositoryPort setupStateRepository,
                           SetupStateService setupStateService,
                           @Autowired(required = false) LlmProviderManagementPort llmProviderManagementPort) {
        this.llmConnectivityPort = Objects.requireNonNull(llmConnectivityPort, "llmConnectivityPort must not be null");
        this.setupStateRepository = Objects.requireNonNull(setupStateRepository, "setupStateRepository must not be null");
        this.setupStateService = Objects.requireNonNull(setupStateService, "setupStateService must not be null");
        this.llmProviderManagementPort = llmProviderManagementPort;
    }

    @Override
    public LlmTestOutcome testLlmProvider(LlmProviderProfile profile, Secret apiKey) {
        Objects.requireNonNull(profile, "profile must not be null");
        return llmConnectivityPort.testConnectivity(profile, apiKey);
    }

    @Override
    public void saveLlmProvider(LlmProviderProfile profile, Secret apiKey) {
        Objects.requireNonNull(profile, "profile must not be null");

        setupStateRepository.saveLlmProfile(profile);
        if (llmProviderManagementPort != null) {
            llmProviderManagementPort.register(profile, apiKey);
        }

        SetupState currentState = setupStateRepository.getSetupState();
        if (currentState == SetupState.DATABASE_CONFIGURED || currentState == SetupState.NOT_CONFIGURED) {
            setupStateService.transitionTo(SetupState.LLM_CONFIGURED);
        } else if (currentState == SetupState.READY) {
            setupStateService.transitionTo(SetupState.LLM_CONFIGURED);
        }
    }
}
