package com.vdev.mcp_oracle.application.service.setup;

import com.vdev.mcp_oracle.adapter.out.state.InMemorySetupStateRepository;
import com.vdev.mcp_oracle.domain.exception.SetupStateException;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmProviderType;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionType;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.vdev.mcp_oracle.domain.model.SetupState;
import com.vdev.mcp_oracle.domain.model.SetupSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SetupStateServiceTest {

    private InMemorySetupStateRepository repository;
    private SetupStateService service;

    @BeforeEach
    void setUp() {
        repository = new InMemorySetupStateRepository(null);
        service = new SetupStateService(repository);
    }

    @Test
    @DisplayName("Returns unconfigured summary initially")
    void returnsUnconfiguredSummary() {
        SetupSummary summary = service.getSetupSummary();

        assertThat(summary.setupState()).isEqualTo(SetupState.NOT_CONFIGURED);
        assertThat(summary.databaseConnected()).isFalse();
        assertThat(summary.llmConfigured()).isFalse();
    }

    @Test
    @DisplayName("Transitions through valid states successfully")
    void transitionsThroughValidStates() {
        assertThat(service.getSetupState()).isEqualTo(SetupState.NOT_CONFIGURED);

        service.transitionTo(SetupState.DATABASE_CONFIGURED);
        assertThat(service.getSetupState()).isEqualTo(SetupState.DATABASE_CONFIGURED);

        service.transitionTo(SetupState.LLM_CONFIGURED);
        assertThat(service.getSetupState()).isEqualTo(SetupState.LLM_CONFIGURED);

        service.transitionTo(SetupState.READY);
        assertThat(service.getSetupState()).isEqualTo(SetupState.READY);
    }

    @Test
    @DisplayName("Rejects invalid state transition from NOT_CONFIGURED to READY")
    void rejectsInvalidStateTransition() {
        assertThatThrownBy(() -> service.transitionTo(SetupState.READY))
                .isInstanceOf(SetupStateException.class)
                .hasMessageContaining("Invalid setup transition from NOT_CONFIGURED to READY");
    }

    @Test
    @DisplayName("Generates complete setup summary when fully configured")
    void generatesCompleteSetupSummary() {
        OracleConnectionProfile oracleProfile = new OracleConnectionProfile(
                "p1",
                "Prod DB",
                "oracle.host",
                1521,
                OracleConnectionType.SERVICE_NAME,
                "FREEPDB1",
                null,
                null,
                "db_user",
                Secret.of("secret"),
                "APP_SCHEMA"
        );
        repository.saveOracleProfile(oracleProfile);
        service.transitionTo(SetupState.DATABASE_CONFIGURED);

        LlmProviderProfile llmProfile = new LlmProviderProfile(
                "llm1",
                "OpenAI",
                LlmProviderType.OPENAI,
                "gpt-4o",
                "https://api.openai.com/v1",
                0.7,
                2000
        );
        repository.saveLlmProfile(llmProfile);
        service.transitionTo(SetupState.LLM_CONFIGURED);
        service.transitionTo(SetupState.READY);

        SetupSummary summary = service.getSetupSummary();
        assertThat(summary.setupState()).isEqualTo(SetupState.READY);
        assertThat(summary.databaseConnected()).isTrue();
        assertThat(summary.databaseConnectionName()).isEqualTo("Prod DB");
        assertThat(summary.databaseHost()).isEqualTo("oracle.host");
        assertThat(summary.databaseDefaultSchema()).isEqualTo("APP_SCHEMA");
        assertThat(summary.llmConfigured()).isTrue();
        assertThat(summary.llmProviderName()).isEqualTo("OPENAI");
        assertThat(summary.llmModelName()).isEqualTo("gpt-4o");
    }
}
