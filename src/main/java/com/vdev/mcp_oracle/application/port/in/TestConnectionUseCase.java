package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.ConnectionProfile;
import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.domain.model.Secret;

/**
 * Inbound port for testing connectivity against a registered profile or candidate profile.
 */
public interface TestConnectionUseCase {

    ConnectionTestOutcome testRegisteredConnection(String connectionId);

    ConnectionTestOutcome testCandidateConnection(ConnectionProfile profile, Secret secret);
}
