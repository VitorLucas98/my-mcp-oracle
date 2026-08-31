package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.lang.Nullable;

/**
 * Request contract for testing Oracle connectivity.
 * Supports either Form A (testing registered ID) or Form B (testing ad-hoc candidate).
 */
public record TestConnectionRequest(
    @Nullable
    @JsonPropertyDescription("Identifier of an already-registered connection profile (Form A)")
    String id,

    @Nullable
    @JsonPropertyDescription("Ad-hoc connection parameters to test without registering (Form B)")
    CandidateConnectionRequest candidate
) {}
