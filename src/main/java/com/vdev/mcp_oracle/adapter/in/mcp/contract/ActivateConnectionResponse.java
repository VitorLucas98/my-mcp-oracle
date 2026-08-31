package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

/**
 * Response contract for activate connection tool.
 */
public record ActivateConnectionResponse(
    String id,
    Boolean active,
    ErrorResponse error
) {
    public static ActivateConnectionResponse success(String id) {
        return new ActivateConnectionResponse(id, true, null);
    }

    public static ActivateConnectionResponse failure(ErrorResponse error) {
        return new ActivateConnectionResponse(null, null, error);
    }
}
