package com.vdev.mcp_oracle.infrastructure.connection;

import com.vdev.mcp_oracle.adapter.out.oracle.DynamicDataSourceManager;
import com.vdev.mcp_oracle.adapter.out.oracle.connection.OracleConnectionFactory;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.exception.ConnectionAlreadyExistsException;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotAvailableException;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotFoundException;
import com.vdev.mcp_oracle.domain.model.*;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe in-memory registry and lifecycle manager for Oracle connection profiles and pools.
 * Implements {@link ConnectionManagementPort} for use cases and {@link DataSourceResolver} for adapters.
 */
@Component
public class ConnectionManager implements ConnectionManagementPort, DataSourceResolver {

    private static final Logger log = LoggerFactory.getLogger(ConnectionManager.class);

    private final OracleConnectionFactory connectionFactory;
    private final SetupStateRepositoryPort setupStateRepository;
    private final DynamicDataSourceManager dynamicDataSourceManager;
    private final ConcurrentMap<String, ManagedConnection> registry = new ConcurrentHashMap<>();
    private final AtomicReference<String> activeConnectionId = new AtomicReference<>();

    public ConnectionManager(OracleConnectionFactory connectionFactory) {
        this(connectionFactory, null, null);
    }

    @Autowired
    public ConnectionManager(OracleConnectionFactory connectionFactory,
                             @Autowired(required = false) SetupStateRepositoryPort setupStateRepository,
                             @Autowired(required = false) DynamicDataSourceManager dynamicDataSourceManager) {
        this.connectionFactory = connectionFactory;
        this.setupStateRepository = setupStateRepository;
        this.dynamicDataSourceManager = dynamicDataSourceManager;
    }

    @Override
    public ConnectionSummary register(ConnectionProfile profile, Secret secret) {
        if (profile == null || profile.id() == null || profile.id().isBlank()) {
            throw new IllegalArgumentException("Profile and profile ID must not be null or blank");
        }

        ManagedConnection managed = new ManagedConnection(profile, secret);
        ManagedConnection existing = registry.putIfAbsent(profile.id(), managed);
        if (existing != null) {
            throw new ConnectionAlreadyExistsException(profile.id());
        }

        log.info("Registered Oracle connection profile '{}'", profile.id());
        return toSummary(managed);
    }

    @Override
    public ConnectionSummary update(ConnectionProfile profile, Secret secret) {
        if (profile == null || profile.id() == null || profile.id().isBlank()) {
            throw new IllegalArgumentException("Profile and profile ID must not be null or blank");
        }

        ManagedConnection existing = registry.get(profile.id());
        if (existing == null) {
            throw new ConnectionNotFoundException(profile.id());
        }

        synchronized (existing) {
            existing.closePool();
            existing.setProfile(profile);
            if (secret != null) {
                existing.setSecret(secret);
            }
            existing.setStatus(ConnectionRuntimeStatus.UNTESTED);
        }

        log.info("Updated Oracle connection profile '{}' and evicted its pool", profile.id());
        return toSummary(existing);
    }

    @Override
    public void remove(String connectionId) {
        if (connectionId == null || connectionId.isBlank()) {
            throw new ConnectionNotFoundException(connectionId);
        }

        ManagedConnection removed = registry.remove(connectionId);
        if (removed == null) {
            throw new ConnectionNotFoundException(connectionId);
        }

        synchronized (removed) {
            removed.closePool();
        }

        activeConnectionId.compareAndSet(connectionId, null);
        log.info("Removed Oracle connection profile '{}' and closed its pool", connectionId);
    }

    @Override
    public List<ConnectionSummary> list() {
        return registry.values().stream()
                .sorted(Comparator.comparing(m -> m.getProfile().id()))
                .map(this::toSummary)
                .toList();
    }

    @Override
    public Optional<ConnectionSummary> get(String connectionId) {
        if (connectionId == null) {
            return Optional.empty();
        }
        ManagedConnection managed = registry.get(connectionId);
        if (managed != null) {
            return Optional.of(toSummary(managed));
        }
        if (setupStateRepository != null) {
            Optional<OracleConnectionProfile> wizardProfile = setupStateRepository.getActiveOracleProfile();
            if (wizardProfile.isPresent()) {
                OracleConnectionProfile p = wizardProfile.get();
                String pid = p.profileId() != null ? p.profileId() : "default";
                if (connectionId.equals(pid) || "default".equals(connectionId)) {
                    ConnectionProfile cp = toConnectionProfile(p);
                    boolean isActive = pid.equals(activeConnectionId.get()) || activeConnectionId.get() == null;
                    return Optional.of(new ConnectionSummary(cp, ConnectionRuntimeStatus.AVAILABLE, isActive));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<ConnectionProfile> getProfile(String connectionId) {
        if (connectionId == null) {
            return Optional.empty();
        }
        ManagedConnection managed = registry.get(connectionId);
        if (managed != null) {
            return Optional.of(managed.getProfile());
        }
        if (setupStateRepository != null) {
            Optional<OracleConnectionProfile> wizardProfile = setupStateRepository.getActiveOracleProfile();
            if (wizardProfile.isPresent()) {
                OracleConnectionProfile p = wizardProfile.get();
                String pid = p.profileId() != null ? p.profileId() : "default";
                if (connectionId.equals(pid) || "default".equals(connectionId)) {
                    return Optional.of(toConnectionProfile(p));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public void activate(String connectionId) {
        if (connectionId == null || (!registry.containsKey(connectionId) && !isWizardProfile(connectionId))) {
            throw new ConnectionNotFoundException(connectionId);
        }
        activeConnectionId.set(connectionId);
        log.info("Activated Oracle connection profile '{}'", connectionId);
    }

    @Override
    public Optional<String> getActiveConnectionId() {
        String active = activeConnectionId.get();
        if (active != null) {
            return Optional.of(active);
        }
        if (setupStateRepository != null) {
            return setupStateRepository.getActiveOracleProfile().map(p -> p.profileId() != null ? p.profileId() : "default");
        }
        return Optional.empty();
    }

    @Override
    public boolean exists(String connectionId) {
        if (connectionId == null) {
            return false;
        }
        if (registry.containsKey(connectionId)) {
            return true;
        }
        return isWizardProfile(connectionId);
    }

    private boolean isWizardProfile(String connectionId) {
        if (setupStateRepository == null) return false;
        Optional<OracleConnectionProfile> wizardProfile = setupStateRepository.getActiveOracleProfile();
        if (wizardProfile.isEmpty()) return false;
        String pid = wizardProfile.get().profileId() != null ? wizardProfile.get().profileId() : "default";
        return connectionId.equals(pid) || "default".equals(connectionId);
    }

    private ConnectionProfile toConnectionProfile(OracleConnectionProfile p) {
        String pid = p.profileId() != null ? p.profileId() : "default";
        return new ConnectionProfile(
                pid,
                p.connectionName() != null ? p.connectionName() : "Default",
                p.host(),
                p.port(),
                p.serviceName(),
                p.sid(),
                p.buildJdbcUrl(),
                p.username(),
                p.defaultSchema(),
                Map.of()
        );
    }

    @Override
    public ConnectionTestOutcome test(ConnectionProfile profile, Secret secret) {
        if (profile == null) {
            throw new IllegalArgumentException("Profile must not be null for testing");
        }

        // If secret was not provided in candidate, check if already registered
        Secret effectiveSecret = secret;
        ManagedConnection registered = profile.id() != null ? registry.get(profile.id()) : null;
        if ((effectiveSecret == null || effectiveSecret.isEmpty()) && registered != null) {
            effectiveSecret = registered.getSecret();
        }

        ConnectionTestOutcome outcome = connectionFactory.testConnection(profile, effectiveSecret);

        if (registered != null) {
            registered.setStatus(outcome.success() ? ConnectionRuntimeStatus.AVAILABLE : ConnectionRuntimeStatus.UNAVAILABLE);
        }

        return outcome;
    }

    @Override
    public DataSource resolve(String connectionId) {
        if (connectionId == null || connectionId.isBlank()) {
            throw new ConnectionNotFoundException(connectionId);
        }

        ManagedConnection managed = registry.get(connectionId);
        if (managed != null) {
            if (managed.getStatus() == ConnectionRuntimeStatus.UNAVAILABLE) {
                throw new ConnectionNotAvailableException(connectionId, "Connection '" + connectionId + "' is currently unavailable.");
            }
            return managed.getOrCreateDataSource(connectionFactory);
        }

        if (setupStateRepository != null && dynamicDataSourceManager != null) {
            Optional<OracleConnectionProfile> wizardProfile = setupStateRepository.getActiveOracleProfile();
            if (wizardProfile.isPresent()) {
                OracleConnectionProfile p = wizardProfile.get();
                String pid = p.profileId() != null ? p.profileId() : "default";
                if (connectionId.equals(pid) || "default".equals(connectionId)) {
                    return dynamicDataSourceManager.getOrCreateDataSource(p);
                }
            }
        }

        throw new ConnectionNotFoundException(connectionId);
    }

    @PreDestroy
    public void shutdown() {
        log.info("Shutting down ConnectionManager and closing all Oracle connection pools");
        for (ManagedConnection managed : registry.values()) {
            synchronized (managed) {
                managed.closePool();
            }
        }
        registry.clear();
    }

    private ConnectionSummary toSummary(ManagedConnection managed) {
        boolean isActive = managed.getProfile().id().equals(activeConnectionId.get());
        return new ConnectionSummary(managed.getProfile(), managed.getStatus(), isActive);
    }

    /**
     * Internal container for a registered profile, its credentials, runtime status, and HikariDataSource.
     */
    private static class ManagedConnection {
        private volatile ConnectionProfile profile;
        private volatile Secret secret;
        private volatile ConnectionRuntimeStatus status;
        private HikariDataSource pool;

        ManagedConnection(ConnectionProfile profile, Secret secret) {
            this.profile = profile;
            this.secret = secret;
            this.status = ConnectionRuntimeStatus.UNTESTED;
        }

        public ConnectionProfile getProfile() {
            return profile;
        }

        public void setProfile(ConnectionProfile profile) {
            this.profile = profile;
        }

        public Secret getSecret() {
            return secret;
        }

        public void setSecret(Secret secret) {
            this.secret = secret;
        }

        public ConnectionRuntimeStatus getStatus() {
            return status;
        }

        public void setStatus(ConnectionRuntimeStatus status) {
            this.status = status;
        }

        public synchronized DataSource getOrCreateDataSource(OracleConnectionFactory factory) {
            if (pool == null || pool.isClosed()) {
                try {
                    pool = factory.createDataSource(profile, secret);
                    status = ConnectionRuntimeStatus.AVAILABLE;
                } catch (Exception ex) {
                    status = ConnectionRuntimeStatus.UNAVAILABLE;
                    throw new ConnectionNotAvailableException(profile.id(),
                            "Failed to initialize connection pool for '" + profile.id() + "': " + ex.getMessage());
                }
            }
            return pool;
        }

        public synchronized void closePool() {
            if (pool != null && !pool.isClosed()) {
                try {
                    pool.close();
                } catch (Exception ex) {
                    log.warn("Error closing connection pool for profile '{}': {}", profile.id(), ex.getMessage());
                }
                pool = null;
            }
        }
    }
}
