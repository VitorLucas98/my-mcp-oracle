package com.vdev.mcp_oracle.domain.policy;

/**
 * Extension point for how a masked column's value (per {@link AccessPolicy#isColumnMasked})
 * is transformed before a result row becomes client-facing (FR-020). A new
 * masking rule is added by implementing this interface — the execute_query
 * pipeline that invokes it is never redesigned.
 */
public interface MaskingStrategy {

    /**
     * @param columnName    the masked column's name.
     * @param originalValue the value read from the database for this column,
     *                      possibly {@code null}.
     * @return the value to expose to the client in place of {@code originalValue}.
     */
    Object mask(String columnName, Object originalValue);
}
