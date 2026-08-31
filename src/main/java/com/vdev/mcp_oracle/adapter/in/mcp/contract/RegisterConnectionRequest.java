package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.lang.Nullable;

import java.util.Map;

/**
 * Request contract for registering a new Oracle connection profile.
 */
public record RegisterConnectionRequest(
    @JsonPropertyDescription("Unique profile identifier matching ^[a-zA-Z0-9_-]{1,64}$")
    String id,

    @JsonPropertyDescription("Human-readable display name")
    String name,

    @Nullable
    @JsonPropertyDescription("Oracle database host (required unless connectionUrl is provided)")
    String host,

    @Nullable
    @JsonPropertyDescription("Oracle database port (1..65535)")
    Integer port,

    @Nullable
    @JsonPropertyDescription("Oracle service name (mutually exclusive with sid)")
    String serviceName,

    @Nullable
    @JsonPropertyDescription("Oracle SID (mutually exclusive with serviceName)")
    String sid,

    @Nullable
    @JsonPropertyDescription("Full Oracle JDBC URL (alternative to host/port/serviceName/sid)")
    String connectionUrl,

    @JsonPropertyDescription("Oracle database username")
    String username,

    @JsonPropertyDescription("Oracle database password (never echoed in responses)")
    String password,

    @Nullable
    @JsonPropertyDescription("Default Oracle schema hint")
    String schema,

    @Nullable
    @JsonPropertyDescription("Additional JDBC connection properties")
    Map<String, String> connectionProperties
) {}
