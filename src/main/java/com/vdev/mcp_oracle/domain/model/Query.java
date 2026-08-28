package com.vdev.mcp_oracle.domain.model;

/**
 * A single, not-yet-validated SQL read request submitted through {@code execute_query}.
 * The record is a plain carrier — length, single-statement, SELECT-only, and
 * AccessPolicy checks are enforced by the SQL validation pipeline, not here.
 */
public record Query(
    String sql
) {}
