package com.vdev.mcp_oracle.infrastructure.config;

import com.vdev.mcp_oracle.adapter.in.mcp.tool.ActivateConnectionTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.DescribeTableTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ExecuteQueryTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.FindColumnsTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ListConnectionsTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ListLlmProvidersTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.ListTablesTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.RegisterConnectionTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.RegisterLlmProviderTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.RemoveConnectionTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.RemoveLlmProviderTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.TestConnectionTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.TestLlmProviderTool;
import com.vdev.mcp_oracle.adapter.in.mcp.tool.UpdateConnectionTool;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring AI 2.0's MCP server annotation scanner only auto-detects the
 * {@code @McpTool} annotation; beans annotated with the chat-tool
 * {@code @Tool} annotation (used throughout this module) must be wired into
 * the server explicitly via a {@link ToolCallbackProvider} bean.
 */
@Configuration
public class McpToolConfig {

    @Bean
    public ToolCallbackProvider mcpToolCallbackProvider(
            ListTablesTool listTablesTool,
            DescribeTableTool describeTableTool,
            FindColumnsTool findColumnsTool,
            ExecuteQueryTool executeQueryTool,
            ActivateConnectionTool activateConnectionTool,
            ListConnectionsTool listConnectionsTool,
            RegisterConnectionTool registerConnectionTool,
            RemoveConnectionTool removeConnectionTool,
            TestConnectionTool testConnectionTool,
            UpdateConnectionTool updateConnectionTool,
            ListLlmProvidersTool listLlmProvidersTool,
            RegisterLlmProviderTool registerLlmProviderTool,
            RemoveLlmProviderTool removeLlmProviderTool,
            TestLlmProviderTool testLlmProviderTool) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(
                        listTablesTool,
                        describeTableTool,
                        findColumnsTool,
                        executeQueryTool,
                        activateConnectionTool,
                        listConnectionsTool,
                        registerConnectionTool,
                        removeConnectionTool,
                        testConnectionTool,
                        updateConnectionTool,
                        listLlmProvidersTool,
                        registerLlmProviderTool,
                        removeLlmProviderTool,
                        testLlmProviderTool)
                .build();
    }
}
