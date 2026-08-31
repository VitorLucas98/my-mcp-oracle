package com.vdev.mcp_oracle.application.port.out;

import com.vdev.mcp_oracle.domain.model.ConnectionContext;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.model.TableMetadata;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface MetadataPort {
    List<TableInfo> findTables(ConnectionContext context, Set<String> allowedSchemas);
    Optional<TableMetadata> describeTable(ConnectionContext context, String schema, String table);
    List<String> findSchemasContaining(ConnectionContext context, String table);
    /**
     * Returns all tables (across every schema) that contain a column whose name
     * matches {@code columnName} case-insensitively. Authorization / deny-list
     * filtering is applied by the application layer, not here.
     */
    List<TableInfo> findTablesByColumn(ConnectionContext context, String columnName);
}
