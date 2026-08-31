package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.lang.Nullable;

/**
 * Request contract for testing LLM provider connectivity.
 * Supports either Form A (testing a registered id) or Form B (testing an
 * ad-hoc candidate). Exactly one of {@code id}/{@code candidate} must be present.
 */
public record TestLlmProviderRequest(
    @Nullable
    @JsonPropertyDescription("Identifier of an already-registered LLM provider profile (Form A)")
    String id,

    @Nullable
    @JsonPropertyDescription("Ad-hoc LLM provider parameters to test without registering (Form B)")
    CandidateLlmProviderRequest candidate
) {}
