package com.vdev.mcp_oracle.domain.model;

/**
 * Result of an LLM provider connectivity probe.
 */
public record LlmTestOutcome(
    boolean success,
    String modelId,
    String errorType
) {}
