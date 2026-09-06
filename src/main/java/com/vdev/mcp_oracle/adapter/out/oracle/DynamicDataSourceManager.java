package com.vdev.mcp_oracle.adapter.out.oracle;

import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotAvailableException;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.Secret;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Manages dynamic DataSource provider lookup and lifecycle pooling for Oracle
 * connections configured via the setup wizard.
 */
@Component
public class DynamicDataSourceManager {

    private static final Logger log = LoggerFactory.getLogger(DynamicDataSourceManager.class);

    private final SetupStateRepositoryPort setupStateRepository;
    private final ConcurrentMap<String, HikariDataSource> pools = new ConcurrentHashMap<>();

    public DynamicDataSourceManager(SetupStateRepositoryPort setupStateRepository) {
        this.setupStateRepository = Objects.requireNonNull(setupStateRepository, "setupStateRepository must not be null");
    }

    /**
     * Resolves the DataSource for the active wizard configuration profile.
     */
    public DataSource getActiveDataSource() {
        OracleConnectionProfile activeProfile = setupStateRepository.getActiveOracleProfile()
                .orElseThrow(() -> new ConnectionNotAvailableException("No active Oracle connection profile is configured."));
        return getOrCreateDataSource(activeProfile);
    }

    /**
     * Resolves or creates a HikariDataSource for the given OracleConnectionProfile.
     */
    public DataSource getOrCreateDataSource(OracleConnectionProfile profile) {
        if (profile == null) {
            throw new IllegalArgumentException("OracleConnectionProfile must not be null");
        }
        String profileId = profile.profileId() != null ? profile.profileId() : "default";

        return pools.compute(profileId, (id, existing) -> {
            if (existing != null && !existing.isClosed()) {
                if (existing.getJdbcUrl().equals(profile.buildJdbcUrl())
                        && Objects.equals(existing.getUsername(), profile.username())) {
                    return existing;
                }
                log.info("Closing outdated connection pool for profile '{}'", id);
                existing.close();
            }
            return createHikariDataSource(profile);
        });
    }

    private HikariDataSource createHikariDataSource(OracleConnectionProfile profile) {
        log.info("Creating dynamic HikariDataSource pool for profile '{}' ({})", profile.profileId(), profile.connectionName());

        HikariConfig config = new HikariConfig();
        String poolName = "OracleMCP-Dynamic-" + (profile.profileId() != null ? profile.profileId() : "pool");
        config.setPoolName(poolName);
        config.setJdbcUrl(profile.buildJdbcUrl());
        config.setUsername(profile.username());

        Secret secret = profile.password();
        if (secret != null && !secret.isEmpty()) {
            config.setPassword(new String(secret.reveal()));
        }

        config.setMaximumPoolSize(10);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(5000);
        config.setIdleTimeout(60000);
        config.setMaxLifetime(1800000);

        try {
            return new HikariDataSource(config);
        } catch (Exception ex) {
            log.error("Failed to initialize dynamic connection pool for profile '{}': {}", profile.profileId(), ex.getMessage());
            throw new ConnectionNotAvailableException(profile.profileId(), "Failed to create DataSource: " + ex.getMessage());
        }
    }

    /**
     * Evicts and closes a DataSource pool by profile ID.
     */
    public void evict(String profileId) {
        HikariDataSource removed = pools.remove(profileId);
        if (removed != null && !removed.isClosed()) {
            try {
                removed.close();
                log.info("Evicted dynamic DataSource pool for profile '{}'", profileId);
            } catch (Exception ex) {
                log.warn("Error closing dynamic DataSource pool for profile '{}': {}", profileId, ex.getMessage());
            }
        }
    }

    @PreDestroy
    public void shutdown() {
        log.info("Shutting down DynamicDataSourceManager and closing all dynamic pools");
        pools.values().forEach(ds -> {
            if (ds != null && !ds.isClosed()) {
                try {
                    ds.close();
                } catch (Exception ex) {
                    log.warn("Error closing dynamic pool during shutdown: {}", ex.getMessage());
                }
            }
        });
        pools.clear();
    }
}
