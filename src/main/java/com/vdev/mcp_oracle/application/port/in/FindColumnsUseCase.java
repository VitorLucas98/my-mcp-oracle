package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.TableInfo;

import java.util.List;

/**
 * Input port for the {@code find_columns} MCP tool.
 */
public interface FindColumnsUseCase {

    List<TableInfo> findColumns(String connectionId, String columnName);

    default List<TableInfo> findColumns(String columnName) {
        return findColumns(null, columnName);
    }
}
