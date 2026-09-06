package com.vdev.mcp_oracle.application.port.in.setup;

import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;

/**
 * Inbound port for testing Oracle database connectivity with candidate parameters.
 */
public interface TestOracleConnectionUseCase {

    /**
     * Executes an isolated connection test using the candidate Oracle connection profile.
     *
     * @param profile the candidate Oracle connection profile
     * @return test outcome with success/failure status, latency, and safe message
     */
    ConnectionTestOutcome testConnection(OracleConnectionProfile profile);
}
