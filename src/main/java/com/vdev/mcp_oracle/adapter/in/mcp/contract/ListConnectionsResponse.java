package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.domain.model.ConnectionSummary;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

import java.util.List;

/**
 * Response contract for list connections tool.
 */
public record ListConnectionsResponse(
    List<ConnectionSummaryItem> connections,
    ErrorResponse error
) {

    public record ConnectionSummaryItem(
        String id,
        String name,
        String status,
        boolean active
    ) {}

    public static ListConnectionsResponse success(List<ConnectionSummary> summaries) {
        List<ConnectionSummaryItem> items = summaries != null
                ? summaries.stream()
                    .map(s -> new ConnectionSummaryItem(
                            s.profile().id(),
                            s.profile().name(),
                            s.status().name(),
                            s.active()))
                    .toList()
                : List.of();
        return new ListConnectionsResponse(items, null);
    }

    public static ListConnectionsResponse failure(ErrorResponse error) {
        return new ListConnectionsResponse(null, error);
    }
}
