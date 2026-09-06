package com.vdev.mcp_oracle.application.service.setup;

import com.vdev.mcp_oracle.application.port.out.setup.OracleConnectivityPort;
import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionType;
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
class OracleSetupServiceTest {

    @Mock
    private OracleConnectivityPort oracleConnectivityPort;

    @Mock
    private SetupStateRepositoryPort setupStateRepository;

    @Mock
    private SetupStateService setupStateService;

    private OracleSetupService oracleSetupService;

    private OracleConnectionProfile sampleProfile;

    @BeforeEach
    void setUp() {
        oracleSetupService = new OracleSetupService(oracleConnectivityPort, setupStateRepository, setupStateService);
        sampleProfile = new OracleConnectionProfile(
                "oracle-default",
                "Dev Database",
                "localhost",
                1521,
                OracleConnectionType.SERVICE_NAME,
                "FREEPDB1",
                null,
                null,
                "mcp_user",
                Secret.of("secret"),
                "HR"
        );
    }

    @Test
    @DisplayName("testConnection delegates to OracleConnectivityPort and returns outcome")
    void shouldDelegateTestConnection() {
        ConnectionTestOutcome expectedOutcome = ConnectionTestOutcome.of(true, "Connected successfully", 42L);
        when(oracleConnectivityPort.testConnectivity(sampleProfile)).thenReturn(expectedOutcome);

        ConnectionTestOutcome outcome = oracleSetupService.testConnection(sampleProfile);

        assertThat(outcome).isEqualTo(expectedOutcome);
        verify(oracleConnectivityPort, times(1)).testConnectivity(sampleProfile);
    }

    @Test
    @DisplayName("testConnection throws NullPointerException when profile is null")
    void shouldThrowWhenTestConnectionProfileIsNull() {
        assertThatThrownBy(() -> oracleSetupService.testConnection(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("saveOracleConnection saves profile and transitions state from NOT_CONFIGURED to DATABASE_CONFIGURED")
    void shouldSaveAndTransitionWhenNotConfigured() {
        when(setupStateRepository.getSetupState()).thenReturn(SetupState.NOT_CONFIGURED);

        oracleSetupService.saveOracleConnection(sampleProfile);

        verify(setupStateRepository, times(1)).saveOracleProfile(sampleProfile);
        verify(setupStateService, times(1)).transitionTo(SetupState.DATABASE_CONFIGURED);
    }

    @Test
    @DisplayName("saveOracleConnection saves profile and transitions state when reconfiguring from READY")
    void shouldSaveAndTransitionWhenReconfiguringFromReady() {
        when(setupStateRepository.getSetupState()).thenReturn(SetupState.READY);

        oracleSetupService.saveOracleConnection(sampleProfile);

        verify(setupStateRepository, times(1)).saveOracleProfile(sampleProfile);
        verify(setupStateService, times(1)).transitionTo(SetupState.DATABASE_CONFIGURED);
    }

    @Test
    @DisplayName("saveOracleConnection saves profile and keeps state when already DATABASE_CONFIGURED")
    void shouldSaveAndKeepStateWhenAlreadyDatabaseConfigured() {
        when(setupStateRepository.getSetupState()).thenReturn(SetupState.DATABASE_CONFIGURED);

        oracleSetupService.saveOracleConnection(sampleProfile);

        verify(setupStateRepository, times(1)).saveOracleProfile(sampleProfile);
        verify(setupStateService, never()).transitionTo(any());
    }

    @Test
    @DisplayName("saveOracleConnection throws NullPointerException when profile is null")
    void shouldThrowWhenSaveProfileIsNull() {
        assertThatThrownBy(() -> oracleSetupService.saveOracleConnection(null))
                .isInstanceOf(NullPointerException.class);
    }
}
