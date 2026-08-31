package com.vdev.mcp_oracle.infrastructure.observability;

import com.vdev.mcp_oracle.application.port.out.AuditPort;
import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LoggingAuditAdapter implements AuditPort {

    private static final Logger log = LoggerFactory.getLogger(LoggingAuditAdapter.class);

    @Override
    public void logEvent(QueryAuditEvent event) {
        log.info("Query Audit - tool={}, connectionId={}, allowed={}, queryHash={}, executionTimeMillis={}, rowCount={}, success={}, errorType={}",
                event.tool(), event.connectionId(), event.allowed(), event.queryHash(), event.executionTimeMillis(), event.rowCount(), event.success(), event.errorType());
    }
}
