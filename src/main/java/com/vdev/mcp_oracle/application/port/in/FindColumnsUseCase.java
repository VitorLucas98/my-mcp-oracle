package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.TableInfo;

import java.util.List;

/**
 * Input port for the {@code find_columns} MCP tool.
 *
 * <p>Returns every authorized table (allowed schema, not denied) that contains
 * a column whose name matches {@code columnName} case-insensitively, consistent
 * with Oracle unquoted-identifier behavior (spec Acceptance Scenario US4.3).
 *
 * <p>An empty result (never {@code null}) is returned when there are no
 * authorized matches, including the case where the only matching table is in a
 * blocked schema or on the deny list (spec Acceptance Scenario US4.2).
 *
 * @throws com.vdev.mcp_oracle.domain.exception.InvalidToolInputException when
 *     {@code columnName} is {@code null} or blank (contracts/find_columns.md).
 */
public interface FindColumnsUseCase {
    List<TableInfo> findColumns(String columnName);
}
