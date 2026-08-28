package com.vdev.mcp_oracle.application.port.out;

import com.vdev.mcp_oracle.domain.model.QueryAuditEvent;

public interface AuditPort {
    void logEvent(QueryAuditEvent event);
}
