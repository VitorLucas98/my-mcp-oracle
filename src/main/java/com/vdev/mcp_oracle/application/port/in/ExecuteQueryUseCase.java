package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.Query;
import com.vdev.mcp_oracle.domain.model.QueryResult;

public interface ExecuteQueryUseCase {

    QueryResult execute(Query query, String connectionId);

    default QueryResult execute(Query query) {
        return execute(query, null);
    }
}
