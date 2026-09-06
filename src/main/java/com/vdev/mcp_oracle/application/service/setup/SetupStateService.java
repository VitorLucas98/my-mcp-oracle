package com.vdev.mcp_oracle.application.service.setup;

import com.vdev.mcp_oracle.application.port.in.setup.CompleteSetupUseCase;
import com.vdev.mcp_oracle.application.port.in.setup.GetSetupStatusUseCase;
import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.exception.SetupStateException;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.SetupState;
import com.vdev.mcp_oracle.domain.model.SetupSummary;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Service managing the wizard lifecycle state machine and sanitized summary projections.
 */
@Service
public class SetupStateService implements GetSetupStatusUseCase, CompleteSetupUseCase {

    private final SetupStateRepositoryPort setupStateRepository;

    public SetupStateService(SetupStateRepositoryPort setupStateRepository) {
        this.setupStateRepository = Objects.requireNonNull(setupStateRepository, "setupStateRepository must not be null");
    }

    @Override
    public SetupState getSetupState() {
        return setupStateRepository.getSetupState();
    }

    @Override
    public SetupSummary getSetupSummary() {
        SetupState state = setupStateRepository.getSetupState();
        Optional<OracleConnectionProfile> oracleOpt = setupStateRepository.getActiveOracleProfile();
        Optional<LlmProviderProfile> llmOpt = setupStateRepository.getActiveLlmProfile();

        boolean dbConnected = (state != SetupState.NOT_CONFIGURED) && oracleOpt.isPresent();
        boolean llmConfigured = (state == SetupState.LLM_CONFIGURED || state == SetupState.READY) && llmOpt.isPresent();

        String dbName = oracleOpt.map(OracleConnectionProfile::connectionName).orElse(null);
        String dbHost = oracleOpt.map(OracleConnectionProfile::host).orElse(null);
        int dbPort = oracleOpt.map(OracleConnectionProfile::port).orElse(0);
        String dbServiceOrSid = oracleOpt.map(p -> {
            if (p.serviceName() != null && !p.serviceName().isBlank()) return p.serviceName();
            if (p.sid() != null && !p.sid().isBlank()) return p.sid();
            return p.customJdbcUrl();
        }).orElse(null);
        String dbUsername = oracleOpt.map(OracleConnectionProfile::username).orElse(null);
        String dbSchema = oracleOpt.map(OracleConnectionProfile::defaultSchema).orElse(null);

        String llmProvider = llmOpt.map(l -> l.providerType() != null ? l.providerType().name() : null).orElse(null);
        String llmModel = llmOpt.map(LlmProviderProfile::model).orElse(null);
        String llmBaseUrl = llmOpt.map(LlmProviderProfile::baseUrl).orElse(null);

        return new SetupSummary(
                state,
                dbConnected,
                dbName,
                dbHost,
                dbPort,
                dbServiceOrSid,
                dbUsername,
                dbSchema,
                llmConfigured,
                llmProvider,
                llmModel,
                llmBaseUrl,
                Instant.now()
        );
    }

    @Override
    public void completeSetup() {
        SetupState currentState = setupStateRepository.getSetupState();
        if (currentState == SetupState.NOT_CONFIGURED || setupStateRepository.getActiveOracleProfile().isEmpty()) {
            throw new SetupStateException(
                    currentState,
                    SetupState.READY,
                    "Cannot complete setup: Oracle database configuration is missing."
            );
        }
        transitionTo(SetupState.READY);
    }

    /**
     * Validates and performs an explicit state transition.
     */
    public void transitionTo(SetupState targetState) {
        Objects.requireNonNull(targetState, "targetState must not be null");
        SetupState currentState = setupStateRepository.getSetupState();

        if (isValidTransition(currentState, targetState)) {
            setupStateRepository.updateSetupState(targetState);
        } else {
            throw new SetupStateException(
                    currentState,
                    targetState,
                    String.format("Invalid setup transition from %s to %s", currentState, targetState)
            );
        }
    }

    private boolean isValidTransition(SetupState current, SetupState target) {
        if (current == target) {
            return true;
        }
        return switch (current) {
            case NOT_CONFIGURED -> target == SetupState.DATABASE_CONFIGURED;
            case DATABASE_CONFIGURED -> target == SetupState.LLM_CONFIGURED
                    || target == SetupState.NOT_CONFIGURED
                    || target == SetupState.READY; // If LLM was optional/preconfigured
            case LLM_CONFIGURED -> target == SetupState.READY
                    || target == SetupState.DATABASE_CONFIGURED;
            case READY -> target == SetupState.DATABASE_CONFIGURED
                    || target == SetupState.LLM_CONFIGURED;
        };
    }
}
