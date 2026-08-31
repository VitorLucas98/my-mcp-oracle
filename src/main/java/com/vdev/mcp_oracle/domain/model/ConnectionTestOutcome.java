package com.vdev.mcp_oracle.domain.model;

/**
 * Result of an Oracle database connectivity probe.
 */
public record ConnectionTestOutcome(
    boolean success,
    String databaseType,
    String errorType
) {}
