package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

import java.util.List;

/**
 * MCP tool output contract for {@code find_columns} (contracts/find_columns.md).
 *
 * <p>On success, {@code tables} is the (possibly empty) list of authorized tables
 * that contain the requested column; {@code error} is {@code null}.
 * On error, {@code tables} is {@code null} and {@code error} describes the failure.
 *
 * @param tables  Authorized tables containing the requested column (never {@code null}
 *                on a successful response, but may be an empty list).
 * @param error   Non-null only when the tool returned an error response.
 */
public record FindColumnsResponse(
        List<TableInfo> tables,
        ErrorResponse error
) {
    public static FindColumnsResponse success(List<TableInfo> tables) {
        return new FindColumnsResponse(tables, null);
    }

    public static FindColumnsResponse failure(ErrorResponse error) {
        return new FindColumnsResponse(null, error);
    }
}
