package com.vdev.mcp_oracle.application.port.out.setup;

import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.SetupState;

import java.util.Optional;

/**
 * Outbound port for querying and persisting wizard setup state and active configuration profiles.
 */
public interface SetupStateRepositoryPort {

    SetupState getSetupState();

    void updateSetupState(SetupState state);

    Optional<OracleConnectionProfile> getActiveOracleProfile();

    void saveOracleProfile(OracleConnectionProfile profile);

    Optional<LlmProviderProfile> getActiveLlmProfile();

    Optional<com.vdev.mcp_oracle.domain.model.Secret> getActiveLlmApiKey();

    void saveLlmProfile(LlmProviderProfile profile);

    void saveLlmProfile(LlmProviderProfile profile, com.vdev.mcp_oracle.domain.model.Secret apiKey);
}
