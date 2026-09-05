package com.vdev.mcp_oracle.domain.model;

/**
 * Supported Oracle JDBC connection URL formats.
 */
public enum OracleConnectionType {
    /**
     * Standard modern connection format using Service Name (e.g., //host:1521/service_name).
     */
    SERVICE_NAME,

    /**
     * Legacy connection format using Oracle System Identifier (e.g., host:1521:SID).
     */
    SID,

    /**
     * Direct custom JDBC connection string.
     */
    DIRECT_URL
}
