package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

/**
 * Response contract for test connection tool.
 */
public record TestConnectionResponse(
    Boolean success,
    String databaseType,
    String errorType,
    ErrorResponse error
) {
    public static TestConnectionResponse outcome(ConnectionTestOutcome outcome) {
        return new TestConnectionResponse(outcome.success(), outcome.databaseType(), outcome.errorType(), null);
    }

    public static TestConnectionResponse failure(ErrorResponse error) {
        return new TestConnectionResponse(null, null, null, error);
    }
}
