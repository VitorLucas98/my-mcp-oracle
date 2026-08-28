package com.vdev.mcp_oracle.domain.model;

import java.util.List;

/**
 * The full, structured outcome of a successful {@code execute_query} invocation.
 *
 * {@code rows} is never {@code null} — an empty list represents a structurally
 * valid empty result set. NULL column values are represented as Java {@code null}
 * inside a {@link QueryRow}'s values map (never omitted, never a sentinel string).
 * {@code rows} must never exceed the configured maximum row count — enforced
 * upstream by the Oracle adapter's row-limiting strategy; this record is just the
 * carrier of an already-limited result.
 */
public record QueryResult(
    List<QueryColumn> columns,
    List<QueryRow> rows,
    QueryExecutionMetadata metadata
) {}
