package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.domain.model.ConnectionSummary;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

/**
 * Response contract for register connection tool.
 */
public record RegisterConnectionResponse(
    String id,
    String name,
    String status,
    Boolean active,
    ErrorResponse error
) {
    public static RegisterConnectionResponse success(ConnectionSummary summary) {
        return new RegisterConnectionResponse(
            summary.profile().id(),
            summary.profile().name(),
            summary.status().name(),
            summary.active(),
            null
        );
    }

    public static RegisterConnectionResponse failure(ErrorResponse error) {
        return new RegisterConnectionResponse(null, null, null, null, error);
    }
}
