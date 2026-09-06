package com.vdev.mcp_oracle.application.port.out.setup;

import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;

/**
 * Outbound port for performing isolated Oracle database connectivity checks.
 */
public interface OracleConnectivityPort {

    /**
     * Attempts a short-lived, isolated connection test against an Oracle database.
     *
     * @param profile the candidate Oracle connection profile
     * @return test outcome containing success status, latency, and sanitized feedback message
     */
    ConnectionTestOutcome testConnectivity(OracleConnectionProfile profile);
}
