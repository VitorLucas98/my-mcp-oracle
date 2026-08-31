package com.vdev.mcp_oracle.domain.model;

import java.time.Instant;

/**
 * One audit entry per tool invocation, produced by the application layer and
 * handed to {@code AuditPort} — the port decides where it is stored (initially:
 * a structured log line).
 *
 * No field here is capable of holding sensitive column values or full SQL text
 * (FR-028, FR-029): SQL is represented only as {@code queryHash}, and query
 * results are represented only as {@code rowCount}.
 */
public record QueryAuditEvent(
    Instant timestamp,
    String tool,
    String connectionId,
    boolean allowed,
    String queryHash,
    long executionTimeMillis,
    int rowCount,
    boolean success,
    String errorType
) {
    public QueryAuditEvent(
        Instant timestamp,
        String tool,
        boolean allowed,
        String queryHash,
        long executionTimeMillis,
        int rowCount,
        boolean success,
        String errorType
    ) {
        this(timestamp, tool, null, allowed, queryHash, executionTimeMillis, rowCount, success, errorType);
    }
}
