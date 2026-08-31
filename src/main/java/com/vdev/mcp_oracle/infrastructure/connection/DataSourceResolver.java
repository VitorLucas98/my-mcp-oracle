package com.vdev.mcp_oracle.infrastructure.connection;

import javax.sql.DataSource;

/**
 * Resolves a live JDBC {@link DataSource} for a given connection identifier.
 * Consumed strictly by adapter-layer components.
 */
public interface DataSourceResolver {

    /**
     * Resolves the DataSource for the specified connection profile ID.
     *
     * @param connectionId the registered connection ID
     * @return the DataSource instance
     * @throws com.vdev.mcp_oracle.domain.exception.ConnectionNotFoundException if the connection ID is not registered
     * @throws com.vdev.mcp_oracle.domain.exception.ConnectionNotAvailableException if the connection cannot be established
     */
    DataSource resolve(String connectionId);
}
