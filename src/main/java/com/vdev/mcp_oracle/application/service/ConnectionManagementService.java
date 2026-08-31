package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.in.*;
import com.vdev.mcp_oracle.application.port.out.ConnectionManagementPort;
import com.vdev.mcp_oracle.domain.exception.ConnectionAlreadyExistsException;
import com.vdev.mcp_oracle.domain.exception.ConnectionNotFoundException;
import com.vdev.mcp_oracle.domain.exception.InvalidConnectionConfigurationException;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.model.*;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Application service implementing connection profile management and validation.
 */
@Service
public class ConnectionManagementService implements
        RegisterConnectionUseCase,
        UpdateConnectionUseCase,
        RemoveConnectionUseCase,
        ListConnectionsUseCase,
        TestConnectionUseCase,
        ActivateConnectionUseCase {

    private static final Pattern ID_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{1,64}$");

    private final ConnectionManagementPort connectionManagementPort;

    public ConnectionManagementService(ConnectionManagementPort connectionManagementPort) {
        this.connectionManagementPort = connectionManagementPort;
    }

    @Override
    public ConnectionSummary registerConnection(ConnectionProfile profile, Secret secret) {
        if (profile == null) {
            throw new InvalidToolInputException("profile", "must not be null");
        }
        validateIdentifier(profile.id());
        validateRequiredNonBlank("name", profile.name());
        validateRequiredNonBlank("username", profile.username());
        if (secret == null || secret.isEmpty()) {
            throw new InvalidToolInputException("password", "must not be blank");
        }
        validateConnectionAddressing(profile);

        if (connectionManagementPort.exists(profile.id())) {
            throw new ConnectionAlreadyExistsException(profile.id());
        }

        return connectionManagementPort.register(profile, secret);
    }

    @Override
    public ConnectionSummary updateConnection(ConnectionProfile profile, Secret secret) {
        if (profile == null) {
            throw new InvalidToolInputException("profile", "must not be null");
        }
        validateIdentifier(profile.id());
        validateRequiredNonBlank("name", profile.name());
        validateRequiredNonBlank("username", profile.username());
        validateConnectionAddressing(profile);

        if (!connectionManagementPort.exists(profile.id())) {
            throw new ConnectionNotFoundException(profile.id());
        }

        return connectionManagementPort.update(profile, secret);
    }

    @Override
    public void removeConnection(String connectionId) {
        validateIdentifier(connectionId);
        if (!connectionManagementPort.exists(connectionId)) {
            throw new ConnectionNotFoundException(connectionId);
        }
        connectionManagementPort.remove(connectionId);
    }

    @Override
    public List<ConnectionSummary> listConnections() {
        return connectionManagementPort.list();
    }

    @Override
    public ConnectionTestOutcome testRegisteredConnection(String connectionId) {
        validateIdentifier(connectionId);
        ConnectionProfile profile = connectionManagementPort.getProfile(connectionId)
                .orElseThrow(() -> new ConnectionNotFoundException(connectionId));
        return connectionManagementPort.test(profile, null);
    }

    @Override
    public ConnectionTestOutcome testCandidateConnection(ConnectionProfile profile, Secret secret) {
        if (profile == null) {
            throw new InvalidToolInputException("candidate", "must not be null");
        }
        validateRequiredNonBlank("username", profile.username());
        if (secret == null || secret.isEmpty()) {
            throw new InvalidToolInputException("password", "must not be blank");
        }
        validateConnectionAddressing(profile);

        return connectionManagementPort.test(profile, secret);
    }

    @Override
    public void activateConnection(String connectionId) {
        validateIdentifier(connectionId);
        if (!connectionManagementPort.exists(connectionId)) {
            throw new ConnectionNotFoundException(connectionId);
        }
        connectionManagementPort.activate(connectionId);
    }

    private void validateIdentifier(String id) {
        if (id == null || id.isBlank()) {
            throw new InvalidToolInputException("id", "must not be blank");
        }
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new InvalidToolInputException("id", "must match ^[a-zA-Z0-9_-]{1,64}$");
        }
    }

    private void validateRequiredNonBlank(String fieldName, String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidToolInputException(fieldName, "must not be blank");
        }
    }

    private void validateConnectionAddressing(ConnectionProfile profile) {
        boolean hasUrl = profile.connectionUrl() != null && !profile.connectionUrl().isBlank();
        boolean hasHost = profile.host() != null && !profile.host().isBlank();

        if (!hasUrl && !hasHost) {
            throw new InvalidConnectionConfigurationException("connection addressing",
                    "either connectionUrl or host+port+(serviceName|sid) must be provided");
        }

        if (!hasUrl) {
            if (profile.port() == null || profile.port() < 1 || profile.port() > 65535) {
                throw new InvalidConnectionConfigurationException("port", "must be between 1 and 65535");
            }
            boolean hasService = profile.serviceName() != null && !profile.serviceName().isBlank();
            boolean hasSid = profile.sid() != null && !profile.sid().isBlank();

            if (!hasService && !hasSid) {
                throw new InvalidConnectionConfigurationException("serviceName/sid",
                        "either serviceName or sid must be provided");
            }
            if (hasService && hasSid) {
                throw new InvalidConnectionConfigurationException("serviceName/sid",
                        "cannot specify both serviceName and sid");
            }
        }
    }
}
