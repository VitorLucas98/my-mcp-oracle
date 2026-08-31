package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.lang.Nullable;

import java.util.Map;

/**
 * Request contract for updating an existing Oracle connection profile.
 */
public record UpdateConnectionRequest(
    @JsonPropertyDescription("Unique identifier of the existing profile to update")
    String id,

    @JsonPropertyDescription("Updated human-readable display name")
    String name,

    @Nullable
    @JsonPropertyDescription("Oracle database host")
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

    @Nullable
    @JsonPropertyDescription("Optional updated password (omitted to keep current secret)")
    String password,

    @Nullable
    @JsonPropertyDescription("Default Oracle schema hint")
    String schema,

    @Nullable
    @JsonPropertyDescription("Additional JDBC connection properties")
    Map<String, String> connectionProperties
) {}
