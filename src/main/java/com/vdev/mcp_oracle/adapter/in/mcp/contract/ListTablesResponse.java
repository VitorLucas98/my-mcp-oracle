package com.vdev.mcp_oracle.adapter.in.mcp.contract;

import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.infrastructure.exception.ErrorResponse;

import java.util.List;

public record ListTablesResponse(
    List<TableInfo> tables,
    ErrorResponse error
) {
    public static ListTablesResponse success(List<TableInfo> tables) {
        return new ListTablesResponse(tables, null);
    }
    
    public static ListTablesResponse failure(ErrorResponse error) {
        return new ListTablesResponse(null, error);
    }
}
