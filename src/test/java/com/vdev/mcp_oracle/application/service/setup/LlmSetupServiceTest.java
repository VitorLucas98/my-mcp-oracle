package com.vdev.mcp_oracle.application.service.setup;

import com.vdev.mcp_oracle.application.port.out.LlmProviderManagementPort;
import com.vdev.mcp_oracle.application.port.out.setup.LlmConnectivityPort;
import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmProviderType;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.domain.model.SetupState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LlmSetupServiceTest {

    @Mock
    private LlmConnectivityPort llmConnectivityPort;

    @Mock
    private SetupStateRepositoryPort setupStateRepository;

    @Mock
    private SetupStateService setupStateService;

    @Mock
    private LlmProviderManagementPort llmProviderManagementPort;

    private LlmSetupService llmSetupService;

    private LlmProviderProfile sampleProfile;
    private Secret sampleApiKey;

    @BeforeEach
    void setUp() {
        llmSetupService = new LlmSetupService(
                llmConnectivityPort,
                setupStateRepository,
                setupStateService,
                llmProviderManagementPort
        );
        sampleProfile = new LlmProviderProfile(
                "openai-default",
                "OpenAI",
                LlmProviderType.OPENAI,
                "gpt-4o",
                "https://api.openai.com/v1",
                null,
                null
        );
        sampleApiKey = Secret.of("sk-test12345");
    }

    @Test
    @DisplayName("testLlmProvider delegates to LlmConnectivityPort and returns outcome")
    void shouldDelegateTestLlmProvider() {
        LlmTestOutcome expectedOutcome = LlmTestOutcome.of(true, "Successfully connected to gpt-4o", 25L);
        when(llmConnectivityPort.testConnectivity(sampleProfile, sampleApiKey)).thenReturn(expectedOutcome);

        LlmTestOutcome outcome = llmSetupService.testLlmProvider(sampleProfile, sampleApiKey);

        assertThat(outcome).isEqualTo(expectedOutcome);
        verify(llmConnectivityPort, times(1)).testConnectivity(sampleProfile, sampleApiKey);
    }

    @Test
    @DisplayName("testLlmProvider throws NullPointerException when profile is null")
    void shouldThrowWhenTestProfileIsNull() {
        assertThatThrownBy(() -> llmSetupService.testLlmProvider(null, sampleApiKey))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("saveLlmProvider saves profile, registers with management port, and transitions state from DATABASE_CONFIGURED to LLM_CONFIGURED")
    void shouldSaveAndTransitionFromDatabaseConfigured() {
        when(setupStateRepository.getSetupState()).thenReturn(SetupState.DATABASE_CONFIGURED);

        llmSetupService.saveLlmProvider(sampleProfile, sampleApiKey);

        verify(setupStateRepository, times(1)).saveLlmProfile(sampleProfile);
        verify(llmProviderManagementPort, times(1)).register(sampleProfile, sampleApiKey);
        verify(setupStateService, times(1)).transitionTo(SetupState.LLM_CONFIGURED);
    }

    @Test
    @DisplayName("saveLlmProvider saves profile and transitions state when reconfiguring from READY")
    void shouldSaveAndTransitionWhenReconfiguringFromReady() {
        when(setupStateRepository.getSetupState()).thenReturn(SetupState.READY);

        llmSetupService.saveLlmProvider(sampleProfile, sampleApiKey);

        verify(setupStateRepository, times(1)).saveLlmProfile(sampleProfile);
        verify(setupStateService, times(1)).transitionTo(SetupState.LLM_CONFIGURED);
    }

    @Test
    @DisplayName("saveLlmProvider throws NullPointerException when profile is null")
    void shouldThrowWhenSaveProfileIsNull() {
        assertThatThrownBy(() -> llmSetupService.saveLlmProvider(null, sampleApiKey))
                .isInstanceOf(NullPointerException.class);
    }
}
