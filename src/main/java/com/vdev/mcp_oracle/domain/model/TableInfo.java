package com.vdev.mcp_oracle.domain.model;

/**
 * A single table reference, as exposed by {@code list_tables} and {@code find_columns}.
 * Every instance MUST already have passed AccessPolicy filtering (allowed schema, not denied).
 */
public record TableInfo(
    String schema,
    String tableName
) {}
