package com.vdev.mcp_oracle.domain.model;

/**
 * Safe, client-facing summary view of a connection profile including its runtime status and active flag.
 */
public record ConnectionSummary(
    ConnectionProfile profile,
    ConnectionRuntimeStatus status,
    boolean active
) {}
