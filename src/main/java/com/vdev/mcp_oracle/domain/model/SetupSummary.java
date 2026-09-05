package com.vdev.mcp_oracle.domain.model;

import java.time.Instant;

/**
 * Sanitized view projection of the configuration wizard status and active profiles,
 * guaranteed never to expose raw secrets or credentials.
 */
public record SetupSummary(
    SetupState setupState,
    boolean databaseConnected,
    String databaseConnectionName,
    String databaseHost,
    int databasePort,
    String databaseServiceOrSid,
    String databaseUsername,
    String databaseDefaultSchema,
    boolean llmConfigured,
    String llmProviderName,
    String llmModelName,
    String llmBaseUrl,
    Instant lastConfiguredAt
) {
    public static SetupSummary unconfigured() {
        return new SetupSummary(
            SetupState.NOT_CONFIGURED,
            false,
            null,
            null,
            0,
            null,
            null,
            null,
            false,
            null,
            null,
            null,
            null
        );
    }
}
