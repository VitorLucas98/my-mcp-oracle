package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

/**
 * Response contract for remove connection tool.
 */
public record RemoveConnectionResponse(
    String id,
    Boolean removed,
    ErrorResponse error
) {
    public static RemoveConnectionResponse success(String id) {
        return new RemoveConnectionResponse(id, true, null);
    }

    public static RemoveConnectionResponse failure(ErrorResponse error) {
        return new RemoveConnectionResponse(null, null, error);
    }
}
