package com.vdev.mcp_oracle.infrastructure.config;

import com.vdev.mcp_oracle.application.port.in.ActivateConnectionUseCase;
import com.vdev.mcp_oracle.application.port.in.RegisterConnectionUseCase;
import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.ConnectionSummary;
import com.vdev.mcp_oracle.domain.model.Secret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DefaultConnectionProfileInitializerTest {

    @Mock
    private RegisterConnectionUseCase registerConnectionUseCase;

    @Mock
    private ActivateConnectionUseCase activateConnectionUseCase;

    @Mock
    private ConnectionSummary connectionSummary;

    private DataSourceProperties dataSourceProperties;
    private DefaultConnectionProfileInitializer initializer;

    @BeforeEach
    void setUp() {
        dataSourceProperties = new DataSourceProperties();
        initializer = new DefaultConnectionProfileInitializer(
                dataSourceProperties, registerConnectionUseCase, activateConnectionUseCase);
    }

    @Test
    void registersAndActivatesDefaultProfileWhenLegacyPropertiesArePresent() {
        dataSourceProperties.setUrl("jdbc:oracle:thin:@//localhost:1521/academydb");
        dataSourceProperties.setUsername("mcp_reader");
        dataSourceProperties.setPassword("mcp_reader_pwd");
        when(registerConnectionUseCase.registerConnection(any(), any())).thenReturn(connectionSummary);

        initializer.run(null);

        ArgumentCaptor<ConnectionProfile> profileCaptor = ArgumentCaptor.forClass(ConnectionProfile.class);
        ArgumentCaptor<Secret> secretCaptor = ArgumentCaptor.forClass(Secret.class);
        verify(registerConnectionUseCase).registerConnection(profileCaptor.capture(), secretCaptor.capture());

        ConnectionProfile profile = profileCaptor.getValue();
        assertEquals("default", profile.id());
        assertEquals("jdbc:oracle:thin:@//localhost:1521/academydb", profile.connectionUrl());
        assertEquals("mcp_reader", profile.username());
        assertEquals(Secret.of("mcp_reader_pwd"), secretCaptor.getValue());

        verify(activateConnectionUseCase).activateConnection("default");
    }

    @Test
    void skipsBootstrapWhenLegacyUrlIsAbsent() {
        dataSourceProperties.setUrl(null);

        initializer.run(null);

        verifyNoInteractions(registerConnectionUseCase, activateConnectionUseCase);
    }

    @Test
    void skipsBootstrapWhenLegacyUrlIsBlank() {
        dataSourceProperties.setUrl("   ");

        initializer.run(null);

        verifyNoInteractions(registerConnectionUseCase, activateConnectionUseCase);
    }
}
