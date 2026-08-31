package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Request contract for removing an LLM provider profile.
 */
public record RemoveLlmProviderRequest(
    @JsonPropertyDescription("Identifier of the LLM provider profile to remove")
    String id
) {}
