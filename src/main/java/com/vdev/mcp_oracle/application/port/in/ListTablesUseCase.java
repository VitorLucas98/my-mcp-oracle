package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.TableInfo;
import java.util.List;

public interface ListTablesUseCase {
    List<TableInfo> listTables();
}
