package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Request contract for activating an Oracle connection profile.
 */
public record ActivateConnectionRequest(
    @JsonPropertyDescription("Unique profile identifier to activate")
    String id
) {}
