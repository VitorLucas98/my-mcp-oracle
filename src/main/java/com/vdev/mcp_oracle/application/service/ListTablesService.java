package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.in.ListTablesUseCase;
import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ListTablesService implements ListTablesUseCase {

    private final MetadataPort metadataPort;
    private final AccessPolicyProvider accessPolicyProvider;
    private final AuditPort auditPort;

    public ListTablesService(MetadataPort metadataPort, AccessPolicyProvider accessPolicyProvider, AuditPort auditPort) {
        this.metadataPort = metadataPort;
        this.accessPolicyProvider = accessPolicyProvider;
        this.auditPort = auditPort;
    }

    @Override
    public List<TableInfo> listTables() {
        long startTime = System.currentTimeMillis();
        boolean success = false;
        String errorType = null;
        List<TableInfo> result = Collections.emptyList();

        try {
            AccessPolicy policy = accessPolicyProvider.getAccessPolicy();
            Set<String> allowedSchemas = policy.allowedSchemas();

            if (allowedSchemas == null || allowedSchemas.isEmpty()) {
                return result;
            }

            List<TableInfo> candidateTables = metadataPort.findTables(allowedSchemas);

            result = candidateTables.stream()
                .filter(t -> policy.isSchemaAllowed(t.schema()))
                .filter(t -> !policy.isTableDenied(t.schema(), t.tableName()))
                .collect(Collectors.toList());
            
            success = true;
            return result;
        } catch (Exception e) {
            errorType = e.getClass().getSimpleName();
            throw e;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            auditPort.logEvent(new QueryAuditEvent(
                Instant.now(),
                "list_tables",
                true,
                null,
                duration,
                result.size(),
                success,
                errorType
            ));
        }
    }
}
