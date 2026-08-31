package com.vdev.mcp_oracle.domain.model;

import java.util.Map;

/**
 * Represents the configuration required to connect to one Oracle database instance.
 * <p>
 * Structurally carries no credentials (passwords are handled separately via {@link Secret}).
 */
public record ConnectionProfile(
    String id,
    String name,
    String host,
    Integer port,
    String serviceName,
    String sid,
    String connectionUrl,
    String username,
    String schema,
    Map<String, String> connectionProperties
) {
    public ConnectionProfile {
        connectionProperties = connectionProperties != null ? Map.copyOf(connectionProperties) : Map.of();
    }
}
