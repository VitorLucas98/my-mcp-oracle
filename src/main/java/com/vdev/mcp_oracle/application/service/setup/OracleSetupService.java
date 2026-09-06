package com.vdev.mcp_oracle.application.service.setup;

import com.vdev.mcp_oracle.application.port.in.setup.SaveOracleConnectionUseCase;
import com.vdev.mcp_oracle.application.port.in.setup.TestOracleConnectionUseCase;
import com.vdev.mcp_oracle.application.port.out.setup.OracleConnectivityPort;
import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.SetupState;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * Service managing Oracle database connection testing and persistence in the configuration wizard.
 */
@Service
public class OracleSetupService implements SaveOracleConnectionUseCase, TestOracleConnectionUseCase {

    private final OracleConnectivityPort oracleConnectivityPort;
    private final SetupStateRepositoryPort setupStateRepository;
    private final SetupStateService setupStateService;

    public OracleSetupService(OracleConnectivityPort oracleConnectivityPort,
                              SetupStateRepositoryPort setupStateRepository,
                              SetupStateService setupStateService) {
        this.oracleConnectivityPort = Objects.requireNonNull(oracleConnectivityPort, "oracleConnectivityPort must not be null");
        this.setupStateRepository = Objects.requireNonNull(setupStateRepository, "setupStateRepository must not be null");
        this.setupStateService = Objects.requireNonNull(setupStateService, "setupStateService must not be null");
    }

    @Override
    public ConnectionTestOutcome testConnection(OracleConnectionProfile profile) {
        Objects.requireNonNull(profile, "profile must not be null");
        return oracleConnectivityPort.testConnectivity(profile);
    }

    @Override
    public void saveOracleConnection(OracleConnectionProfile profile) {
        Objects.requireNonNull(profile, "profile must not be null");
        setupStateRepository.saveOracleProfile(profile);

        SetupState currentState = setupStateRepository.getSetupState();
        if (currentState == SetupState.NOT_CONFIGURED) {
            setupStateService.transitionTo(SetupState.DATABASE_CONFIGURED);
        } else if (currentState == SetupState.READY || currentState == SetupState.LLM_CONFIGURED) {
            setupStateService.transitionTo(SetupState.DATABASE_CONFIGURED);
        }
    }
}
