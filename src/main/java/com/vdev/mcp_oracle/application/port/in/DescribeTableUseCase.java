package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.TableMetadata;
import java.util.Optional;

public interface DescribeTableUseCase {
    Optional<TableMetadata> describeTable(String connectionId, String schema, String table);

    default Optional<TableMetadata> describeTable(String schema, String table) {
        return describeTable(null, schema, table);
    }
}
