package com.vdev.mcp_oracle.application.port.out;

import com.vdev.mcp_oracle.domain.model.ConnectionContext;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;

public interface QueryExecutionPort {

    /**
     * Executes an already-validated, already-authorized single {@code SELECT}
     * statement, applying {@code maxRows}/{@code timeoutSeconds} at the JDBC
     * layer (research.md §6-7) and masking any column in {@code accessPolicy}'s
     * masked-columns set before a row is considered final.
     */
    QueryResult execute(ConnectionContext context, String sql, int maxRows, int timeoutSeconds, AccessPolicy accessPolicy);
}
