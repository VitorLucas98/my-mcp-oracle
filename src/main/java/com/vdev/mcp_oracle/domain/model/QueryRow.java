package com.vdev.mcp_oracle.domain.model;

import java.util.Map;

/**
 * A single row of a query result: column name -> value.
 *
 * Value types are limited to the safe, serializable set produced by the Oracle
 * adapter's mapping layer: {@link String}, numeric ({@code BigDecimal}/{@code Long}/
 * {@code Double}), temporal ({@code LocalDate}/{@code LocalDateTime}/{@code OffsetDateTime}),
 * {@link Boolean}, or {@code null}. Large object types are never held as raw
 * driver-specific handles ({@code Clob}, {@code Blob}, {@code ResultSet}) — instead:
 *
 * <ul>
 *   <li>CLOB -&gt; materialized as a {@link String} up to a configurable maximum inline
 *       character length; if the LOB exceeds that length, the value is replaced with a
 *       truncation marker (e.g. {@code "<clob truncated: N chars>"}).</li>
 *   <li>BLOB -&gt; never inlined as raw bytes; represented as a marker describing its
 *       size (e.g. {@code "<blob: N bytes>"}), since binary data has no safe textual
 *       MCP representation.</li>
 * </ul>
 *
 * Masked columns have their value replaced with the fixed masking placeholder
 * (e.g. {@code "***MASKED***"}) by the masking stage before a {@code QueryRow} is
 * considered final/client-facing.
 */
public record QueryRow(
    Map<String, Object> values
) {}
