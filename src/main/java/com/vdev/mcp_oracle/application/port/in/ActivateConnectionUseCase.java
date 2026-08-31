package com.vdev.mcp_oracle.application.port.in;

/**
 * Inbound port for activating an Oracle connection profile.
 */
public interface ActivateConnectionUseCase {

    void activateConnection(String connectionId);
}
