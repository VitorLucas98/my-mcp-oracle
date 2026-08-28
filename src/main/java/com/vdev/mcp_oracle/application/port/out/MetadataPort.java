package com.vdev.mcp_oracle.application.port.out;

import com.vdev.mcp_oracle.domain.model.TableInfo;
import java.util.List;
import java.util.Set;

public interface MetadataPort {
    List<TableInfo> findTables(Set<String> allowedSchemas);
}
