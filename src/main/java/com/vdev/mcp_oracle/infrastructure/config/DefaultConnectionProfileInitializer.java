package com.vdev.mcp_oracle.infrastructure.config;

import com.vdev.mcp_oracle.application.port.in.ActivateConnectionUseCase;
import com.vdev.mcp_oracle.application.port.in.RegisterConnectionUseCase;
import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.Secret;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.stereotype.Component;

/**
 * Bootstraps a {@code "default"} connection profile from the legacy Spec 001
 * {@code spring.datasource.*} properties (backed by {@code ORACLE_URL}/{@code ORACLE_USERNAME}/
 * {@code ORACLE_PASSWORD}) so unmodified Spec 001 clients keep working with zero reconfiguration.
 */
@Component
public class DefaultConnectionProfileInitializer implements ApplicationRunner {

    static final String DEFAULT_CONNECTION_ID = "default";

    private static final Logger log = LoggerFactory.getLogger(DefaultConnectionProfileInitializer.class);

    private final DataSourceProperties dataSourceProperties;
    private final RegisterConnectionUseCase registerConnectionUseCase;
    private final ActivateConnectionUseCase activateConnectionUseCase;

    public DefaultConnectionProfileInitializer(
            DataSourceProperties dataSourceProperties,
            RegisterConnectionUseCase registerConnectionUseCase,
            ActivateConnectionUseCase activateConnectionUseCase) {
        this.dataSourceProperties = dataSourceProperties;
        this.registerConnectionUseCase = registerConnectionUseCase;
        this.activateConnectionUseCase = activateConnectionUseCase;
    }

    @Override
    public void run(ApplicationArguments args) {
        String url = dataSourceProperties.getUrl();
        if (url == null || url.isBlank()) {
            log.info("No legacy spring.datasource.url configured; skipping default connection bootstrap");
            return;
        }

        ConnectionProfile profile = new ConnectionProfile(
                DEFAULT_CONNECTION_ID,
                DEFAULT_CONNECTION_ID,
                null,
                null,
                null,
                null,
                url,
                dataSourceProperties.getUsername(),
                null,
                null
        );

        try {
            registerConnectionUseCase.registerConnection(profile, Secret.of(dataSourceProperties.getPassword()));
        } catch (com.vdev.mcp_oracle.domain.exception.ConnectionAlreadyExistsException ignored) {
            // Profile already registered, proceed to activate
        }
        activateConnectionUseCase.activateConnection(DEFAULT_CONNECTION_ID);
        log.info("Registered and activated default connection profile from legacy datasource properties");
    }
}
