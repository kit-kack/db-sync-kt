package com.kit.dbsync.web.ai.mcp

import org.springframework.ai.tool.ToolCallbackProvider
import org.springframework.ai.tool.method.MethodToolCallbackProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * MCP Server 工具注册配置
 *
 * 通过 ToolCallbackProvider 把 @Tool 注解的方法注册为 MCP 工具，
 * 由 spring-ai-starter-mcp-server-webmvc 自动装配到 MCP Server。
 */
@Configuration
class McpServerConfig {

    @Bean
    fun mcpToolCallbackProvider(
        vitePressDocsTool: VitePressDocsTool,
        dbSyncMcpTools: DbSyncMcpTools,
        interceptorMcpTools: InterceptorMcpTools,
        scriptDebugMcpTools: ScriptDebugMcpTools,
    ): ToolCallbackProvider {
        return MethodToolCallbackProvider.builder()
            .toolObjects(vitePressDocsTool, dbSyncMcpTools, interceptorMcpTools, scriptDebugMcpTools)
            .build()
    }
}
