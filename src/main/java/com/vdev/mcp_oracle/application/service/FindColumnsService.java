package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.in.FindColumnsUseCase;
import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.MetadataPort;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import com.vdev.mcp_oracle.domain.model.TableInfo;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.security.IdentifierValidator;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Application service implementing {@link FindColumnsUseCase}.
 *
 * <p>Pipeline (spec Acceptance Scenarios US4.1–US4.3):
 * <ol>
 *   <li>Validate that {@code columnName} is non-blank (INVALID_INPUT if not).</li>
 *   <li>Obtain the current {@link AccessPolicy}.</li>
 *   <li>Delegate discovery to {@link MetadataPort#findTablesByColumn} — the adapter
 *       does the UPPER-based case-insensitive match at the database level.</li>
 *   <li>Filter results through AccessPolicy: keep only tables whose schema is
 *       allowed AND that are not on the deny list (deny-over-allow precedence).</li>
 *   <li>Emit an {@link QueryAuditEvent} via {@link AuditPort} — always, even on
 *       rejection or empty result.</li>
 * </ol>
 */
@Service
public class FindColumnsService implements FindColumnsUseCase {

    private final MetadataPort metadataPort;
    private final AccessPolicyProvider accessPolicyProvider;
    private final AuditPort auditPort;
    private final IdentifierValidator identifierValidator;

    @org.springframework.beans.factory.annotation.Autowired
    public FindColumnsService(
            MetadataPort metadataPort,
            AccessPolicyProvider accessPolicyProvider,
            AuditPort auditPort,
            IdentifierValidator identifierValidator) {
        this.metadataPort = metadataPort;
        this.accessPolicyProvider = accessPolicyProvider;
        this.auditPort = auditPort;
        this.identifierValidator = identifierValidator;
    }

    public FindColumnsService(
            MetadataPort metadataPort,
            AccessPolicyProvider accessPolicyProvider,
            AuditPort auditPort) {
        this(metadataPort, accessPolicyProvider, auditPort, new IdentifierValidator());
    }

    @Override
    public List<TableInfo> findColumns(String columnName) {
        long startTime = System.currentTimeMillis();
        boolean success = false;
        String errorType = null;
        List<TableInfo> result = Collections.emptyList();

        try {
            // Stage 1: validate input structurally before any AccessPolicy or DB access
            identifierValidator.validate("columnName", columnName);

            // Stage 2: obtain policy
            AccessPolicy policy = accessPolicyProvider.getAccessPolicy();

            // Stage 3: discover via adapter (case-insensitive match done at DB level)
            List<TableInfo> candidates = metadataPort.findTablesByColumn(columnName);

            // Stage 4: apply AccessPolicy filtering (schema allowed + not denied)
            result = candidates.stream()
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
            // Audit event always emitted — even on rejection (FR-027)
            auditPort.logEvent(new QueryAuditEvent(
                    Instant.now(),
                    "find_columns",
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
