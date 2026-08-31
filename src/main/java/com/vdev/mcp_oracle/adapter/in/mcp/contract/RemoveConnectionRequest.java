package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Request contract for removing an existing Oracle connection profile.
 */
public record RemoveConnectionRequest(
    @JsonPropertyDescription("Unique profile identifier to remove")
    String id
) {}
