package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.ConnectionSummary;
import com.vdev.mcp_oracle.domain.model.Secret;

/**
 * Inbound port for registering a new Oracle connection profile.
 */
public interface RegisterConnectionUseCase {

    ConnectionSummary registerConnection(ConnectionProfile profile, Secret secret);
}
