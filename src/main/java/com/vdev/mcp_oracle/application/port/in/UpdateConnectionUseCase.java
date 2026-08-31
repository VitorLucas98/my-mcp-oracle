package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.ConnectionSummary;
import com.vdev.mcp_oracle.domain.model.Secret;

/**
 * Inbound port for updating an existing Oracle connection profile.
 */
public interface UpdateConnectionUseCase {

    ConnectionSummary updateConnection(ConnectionProfile profile, Secret secret);
}
