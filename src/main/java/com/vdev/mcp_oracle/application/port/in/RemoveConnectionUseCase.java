package com.vdev.mcp_oracle.application.port.in;

/**
 * Inbound port for removing an Oracle connection profile.
 */
public interface RemoveConnectionUseCase {

    void removeConnection(String connectionId);
}
