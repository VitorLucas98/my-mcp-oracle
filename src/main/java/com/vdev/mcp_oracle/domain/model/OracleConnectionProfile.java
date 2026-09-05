package com.vdev.mcp_oracle.domain.model;

import java.util.Objects;

/**
 * Domain record representing an Oracle Database connection profile with structured URL construction.
 */
public record OracleConnectionProfile(
    String profileId,
    String connectionName,
    String host,
    int port,
    OracleConnectionType connectionType,
    String serviceName,
    String sid,
    String customJdbcUrl,
    String username,
    Secret password,
    String defaultSchema
) {
    public OracleConnectionProfile {
        Objects.requireNonNull(connectionType, "connectionType must not be null");
    }

    /**
     * Constructs the standard Oracle JDBC Thin connection URL based on configured parameters.
     */
    public String buildJdbcUrl() {
        if (connectionType == OracleConnectionType.DIRECT_URL && customJdbcUrl != null && !customJdbcUrl.isBlank()) {
            return customJdbcUrl.trim();
        }
        if (connectionType == OracleConnectionType.SID) {
            return String.format("jdbc:oracle:thin:@%s:%d:%s", host, port, sid != null ? sid.trim() : "");
        }
        // Default SERVICE_NAME
        String svc = (serviceName != null && !serviceName.isBlank()) ? serviceName.trim() : "FREEPDB1";
        return String.format("jdbc:oracle:thin:@//%s:%d/%s", host, port, svc);
    }
}
