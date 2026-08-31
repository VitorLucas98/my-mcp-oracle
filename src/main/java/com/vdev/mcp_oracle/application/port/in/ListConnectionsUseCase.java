package com.vdev.mcp_oracle.application.port.in;

import com.vdev.mcp_oracle.domain.model.ConnectionSummary;
import java.util.List;

/**
 * Inbound port for listing all registered Oracle connection profiles.
 */
public interface ListConnectionsUseCase {

    List<ConnectionSummary> listConnections();
}
