package com.vdev.mcp_oracle.application.port.in.setup;

import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;

/**
 * Inbound port for saving and activating an Oracle database connection profile.
 */
public interface SaveOracleConnectionUseCase {

    /**
     * Persists the Oracle connection profile and transitions the wizard state to DATABASE_CONFIGURED.
     *
     * @param profile the Oracle connection profile to save
     */
    void saveOracleConnection(OracleConnectionProfile profile);
}
