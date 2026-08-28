package com.vdev.mcp_oracle.domain.policy;

import java.util.Set;

/**
 * The configured access-control state that governs every tool. This is a
 * domain policy object, not merely configuration data — it exposes the
 * decision functions used by the application layer's authorization step.
 *
 * <p>Identifier comparisons are case-insensitive and whitespace-trimmed,
 * matching standard Oracle unquoted-identifier behavior; normalization is
 * centralized here rather than duplicated at each call site.
 *
 * <p>{@code isTableDenied} is independent of, and MUST be checked in addition
 * to, {@code isSchemaAllowed} — a denied table is rejected even when its
 * schema is allowed (deny-over-allow precedence, FR-022, FR-023 fail-closed).
 */
public record AccessPolicy(
    Set<String> allowedSchemas,
    Set<String> deniedTables,
    Set<String> maskedColumns
) {

    /**
     * @return {@code true} when {@code schema} is in the configured
     *     allowed-schemas set. An empty/missing set means no schema is
     *     exposed (fail-closed default).
     */
    public boolean isSchemaAllowed(String schema) {
        return allowedSchemas.contains(normalize(schema));
    }

    /**
     * @return {@code true} when {@code schema}.{@code table} is on the
     *     configured denied-tables list, regardless of whether its schema is
     *     otherwise allowed.
     */
    public boolean isTableDenied(String schema, String table) {
        return deniedTables.contains(normalize(schema) + "." + normalize(table));
    }

    /**
     * @return {@code true} when {@code columnName} is on the configured
     *     masked-columns list and must have its value replaced by the
     *     masking stage before a result row is client-facing.
     */
    public boolean isColumnMasked(String columnName) {
        return maskedColumns.contains(normalize(columnName));
    }

    /**
     * Normalizes an Oracle identifier for case-insensitive, whitespace-trimmed
     * comparison.
     */
    private static String normalize(String identifier) {
        return identifier.trim().toUpperCase();
    }
}
