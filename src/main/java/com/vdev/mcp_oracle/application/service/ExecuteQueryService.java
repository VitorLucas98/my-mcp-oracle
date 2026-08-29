package com.vdev.mcp_oracle.application.service;

import com.vdev.mcp_oracle.application.port.in.ExecuteQueryUseCase;
import com.vdev.mcp_oracle.application.port.out.AccessPolicyProvider;
import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.application.port.out.QueryExecutionPort;
import com.vdev.mcp_oracle.domain.exception.InvalidSqlException;
import com.vdev.mcp_oracle.domain.exception.InvalidToolInputException;
import com.vdev.mcp_oracle.domain.exception.QueryLimitExceededException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedSchemaException;
import com.vdev.mcp_oracle.domain.exception.UnauthorizedTableException;
import com.vdev.mcp_oracle.domain.exception.UnsupportedSqlCommandException;
import com.vdev.mcp_oracle.domain.model.Query;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import com.vdev.mcp_oracle.domain.model.QueryResult;
import com.vdev.mcp_oracle.domain.policy.AccessPolicy;
import com.vdev.mcp_oracle.infrastructure.config.OracleSecurityProperties;
import com.vdev.mcp_oracle.infrastructure.security.SqlTableReference;
import com.vdev.mcp_oracle.infrastructure.security.SqlValidator;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.List;

/**
 * Executes the normative {@code execute_query} pipeline (contracts/execute_query.md):
 * input validation -> max-length check -> structural parse/statement-type check
 * -> schema/table authorization -> execution -> result mapping/masking, with an
 * audit event emitted regardless of which stage the request stopped at.
 */
@Service
public class ExecuteQueryService implements ExecuteQueryUseCase {

    private final SqlValidator sqlValidator;
    private final QueryExecutionPort queryExecutionPort;
    private final AccessPolicyProvider accessPolicyProvider;
    private final OracleSecurityProperties securityProperties;
    private final AuditPort auditPort;

    public ExecuteQueryService(SqlValidator sqlValidator, QueryExecutionPort queryExecutionPort,
            AccessPolicyProvider accessPolicyProvider, OracleSecurityProperties securityProperties,
            AuditPort auditPort) {
        this.sqlValidator = sqlValidator;
        this.queryExecutionPort = queryExecutionPort;
        this.accessPolicyProvider = accessPolicyProvider;
        this.securityProperties = securityProperties;
        this.auditPort = auditPort;
    }

    @Override
    public QueryResult execute(Query query) {
        long startTime = System.currentTimeMillis();
        boolean allowed = true;
        boolean success = false;
        String errorType = null;
        QueryResult result = null;
        String sql = query.sql();

        try {
            if (sql == null || sql.isBlank()) {
                throw new InvalidToolInputException("sql", "SQL statement must be non-blank");
            }

            int maxSqlLength = securityProperties.getMaxSqlLength();
            if (sql.length() > maxSqlLength) {
                throw new QueryLimitExceededException(sql.length(), maxSqlLength);
            }

            List<SqlTableReference> tableReferences = sqlValidator.validate(sql);

            AccessPolicy policy = accessPolicyProvider.getAccessPolicy();
            for (SqlTableReference reference : tableReferences) {
                String schema = reference.schema();
                if (schema == null || schema.isBlank()) {
                    throw new UnauthorizedSchemaException("<unqualified>." + reference.tableName());
                }
                if (!policy.isSchemaAllowed(schema)) {
                    throw new UnauthorizedSchemaException(schema);
                }
                if (policy.isTableDenied(schema, reference.tableName())) {
                    throw new UnauthorizedTableException(schema, reference.tableName());
                }
            }

            result = queryExecutionPort.execute(sql, securityProperties.getMaxRows(),
                    securityProperties.getTimeoutSeconds(), policy);
            success = true;
            return result;
        } catch (InvalidToolInputException | QueryLimitExceededException | InvalidSqlException
                | UnsupportedSqlCommandException | UnauthorizedSchemaException | UnauthorizedTableException e) {
            allowed = false;
            errorType = e.getClass().getSimpleName();
            throw e;
        } catch (Exception e) {
            errorType = e.getClass().getSimpleName();
            throw e;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            int rowCount = result != null ? result.metadata().rowCount() : 0;
            auditPort.logEvent(new QueryAuditEvent(
                    Instant.now(),
                    "execute_query",
                    allowed,
                    queryHash(sql),
                    duration,
                    rowCount,
                    success,
                    errorType
            ));
        }
    }

    private String queryHash(String sql) {
        if (sql == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(sql.trim().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return null;
        }
    }
}
