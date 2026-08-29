package com.vdev.mcp_oracle.infrastructure.security;

/**
 * A table reference extracted from submitted SQL, prior to authorization
 * (contrast with {@link com.vdev.mcp_oracle.domain.model.TableInfo}, which is
 * only ever constructed for objects that already cleared {@code AccessPolicy}).
 * {@code schema} is {@code null} when the SQL referenced the table without a
 * schema qualifier.
 */
public record SqlTableReference(String schema, String tableName) {}
