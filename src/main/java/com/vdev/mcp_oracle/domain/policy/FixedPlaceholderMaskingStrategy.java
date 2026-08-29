package com.vdev.mcp_oracle.domain.policy;

/**
 * Default {@link MaskingStrategy}: every masked column's value is replaced
 * with a single fixed placeholder, regardless of the original value (FR-019).
 */
public class FixedPlaceholderMaskingStrategy implements MaskingStrategy {

    public static final String PLACEHOLDER = "***MASKED***";

    @Override
    public Object mask(String columnName, Object originalValue) {
        return PLACEHOLDER;
    }
}
