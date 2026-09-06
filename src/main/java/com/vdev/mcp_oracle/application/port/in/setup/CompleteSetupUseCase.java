package com.vdev.mcp_oracle.application.port.in.setup;

/**
 * Inbound port to finalize the configuration wizard and transition system to READY.
 */
public interface CompleteSetupUseCase {

    /**
     * Validates prerequisites and completes the wizard setup lifecycle.
     */
    void completeSetup();
}
