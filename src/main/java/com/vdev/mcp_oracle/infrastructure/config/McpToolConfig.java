package com.vdev.mcp_oracle.infrastructure.config;

import com.vdev.mcp_oracle.adapter.in.mcp.tool.DescribeTableTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ExecuteQueryTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.FindColumnsTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ListTablesTool;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exposes the four read-only Oracle {@code @Tool} adapters to the Spring AI MCP server.
 */
@Configuration
public class McpToolConfig {

    @Bean
    public ToolCallbackProvider oracleToolCallbackProvider(
            ListTablesTool listTablesTool,
            DescribeTableTool describeTableTool,
            FindColumnsTool findColumnsTool,
            ExecuteQueryTool executeQueryTool) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(listTablesTool, describeTableTool, findColumnsTool, executeQueryTool)
                .build();
    }
}
