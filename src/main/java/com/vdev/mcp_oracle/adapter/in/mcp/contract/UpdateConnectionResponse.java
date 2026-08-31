package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.domain.model.ConnectionSummary;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

/**
 * Response contract for update connection tool.
 */
public record UpdateConnectionResponse(
    String id,
    String name,
    String status,
    Boolean active,
    ErrorResponse error
) {
    public static UpdateConnectionResponse success(ConnectionSummary summary) {
        return new UpdateConnectionResponse(
            summary.profile().id(),
            summary.profile().name(),
            summary.status().name(),
            summary.active(),
            null
        );
    }

    public static UpdateConnectionResponse failure(ErrorResponse error) {
        return new UpdateConnectionResponse(null, null, null, null, error);
    }
}
