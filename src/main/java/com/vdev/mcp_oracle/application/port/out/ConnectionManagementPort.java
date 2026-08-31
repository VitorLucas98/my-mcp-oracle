package com.vdev.mcp_oracle.application.port.out;

import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.ConnectionSummary;
import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;

import java.util.List;
import java.util.Optional;

/**
 * Output port for managing Oracle connection profiles and runtime registry state.
 * Uses domain-safe types only (no JDBC or framework types).
 */
public interface ConnectionManagementPort {

    ConnectionSummary register(ConnectionProfile profile, Secret secret);

    ConnectionSummary update(ConnectionProfile profile, Secret secret);

    void remove(String connectionId);

    List<ConnectionSummary> list();

    Optional<ConnectionSummary> get(String connectionId);

    Optional<ConnectionProfile> getProfile(String connectionId);

    void activate(String connectionId);

    Optional<String> getActiveConnectionId();

    boolean exists(String connectionId);

    ConnectionTestOutcome test(ConnectionProfile profile, Secret secret);
}
