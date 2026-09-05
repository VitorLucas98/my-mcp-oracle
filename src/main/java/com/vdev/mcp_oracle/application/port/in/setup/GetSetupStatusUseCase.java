package com.vdev.mcp_oracle.application.port.in.setup;

import com.vdev.mcp_oracle.domain.model.SetupState;
import com.vdev.mcp_oracle.domain.model.SetupSummary;

/**
 * Inbound port for querying the current wizard lifecycle state and sanitized setup summary.
 */
public interface GetSetupStatusUseCase {

    SetupSummary getSetupSummary();

    SetupState getSetupState();
}
