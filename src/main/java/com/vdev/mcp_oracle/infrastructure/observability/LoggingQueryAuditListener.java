package com.vdev.mcp_oracle.infrastructure.observability;

import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Audit listener that formats and emits sanitized query audit log messages.
 * Ensures zero credential leakage, raw SQL statements, or unmasked secrets in logs.
 */
@Component
public class LoggingQueryAuditListener {

    private static final Logger log = LoggerFactory.getLogger(LoggingQueryAuditListener.class);

    public void onQueryAudit(QueryAuditEvent event) {
        if (event == null) {
            return;
        }
        log.info("Query Audit - tool={}, connectionId={}, allowed={}, queryHash={}, executionTimeMillis={}, rowCount={}, success={}, errorType={}",
                event.tool(),
                event.connectionId(),
                event.allowed(),
                event.queryHash(),
                event.executionTimeMillis(),
                event.rowCount(),
                event.success(),
                event.errorType()
        );
    }
}
