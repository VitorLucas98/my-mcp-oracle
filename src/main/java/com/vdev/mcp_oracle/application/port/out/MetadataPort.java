package com.vdev.mcp_oracle.application.port.out;

import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.model.TableMetadata;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface MetadataPort {
    List<TableInfo> findTables(Set<String> allowedSchemas);
    Optional<TableMetadata> describeTable(String schema, String table);
    List<String> findSchemasContaining(String table);
    /**
     * Returns all tables (across every schema) that contain a column whose name
     * matches {@code columnName} case-insensitively.  Authorization / deny-list
     * filtering is applied by the application layer, not here.
     */
    List<TableInfo> findTablesByColumn(String columnName);
}
