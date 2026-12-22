package com.kit.dbsync.web.ai.mcp

import com.fasterxml.jackson.databind.ObjectMapper
import com.kit.dbsync.ext.script.debugExecuteKotlinScript
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserRole
import org.springframework.ai.tool.annotation.Tool
import org.springframework.ai.tool.annotation.ToolParam
import org.springframework.stereotype.Component

/**
 * 脚本调试 MCP 工具
 *
 * 使用 H2 内存数据库模拟 dev / test 环境，通过 [debugExecuteKotlinScript] 执行 Kotlin 调试脚本。
 */
@Component
class ScriptDebugMcpTools(
    private val securityService: SecurityService,
    private val objectMapper: ObjectMapper,
) {

    @Tool(
        name = "debug_script",
        description = "调试执行 Kotlin 同步脚本（仅管理员可调用）：使用 H2 内存数据库分别初始化 dev 与 test 环境后执行脚本并返回脚本返回值（JSON）。configuration 为同步 YAML 配置，必须包含 dataSource 的 driverClassName、dialect、username、password 等字段，dataSource.dev / dataSource.test 的 jdbcUrl 必须是 jdbc:h2:mem:... 地址；devInitSql / testInitSql 分别用于初始化两个 H2 内存库；attrs 为脚本上下文 context.attrs 中可用的属性。同一服务进程内多次调试时请使用不同的 H2 内存库名，或保持密码一致，避免内存库已存在导致账号密码不匹配。",
    )
    fun debugScript(
        @ToolParam(description = "要调试执行的 Kotlin 脚本内容")
        script: String,
        @ToolParam(
            description = "同步 YAML 配置，dataSource.dev 与 dataSource.test 的 jdbcUrl 必须为 H2 内存数据库地址（jdbc:h2:mem:...）",
        )
        configuration: String,
        @ToolParam(description = "dev 环境 H2 内存库初始化 SQL，默认空", required = false)
        devInitSql: String? = null,
        @ToolParam(description = "test 环境 H2 内存库初始化 SQL，默认空", required = false)
        testInitSql: String? = null,
        @ToolParam(description = "脚本上下文 context.attrs 可用的属性映射，默认空", required = false)
        attrs: Map<String, Any?>? = null,
    ): String {
        this.requireAdmin()
        val result = debugExecuteKotlinScript(
            devInitSql = devInitSql.orEmpty(),
            testInitSql = testInitSql.orEmpty(),
            configuration = configuration,
            script = script,
            attrs = attrs.orEmpty(),
        )
        return objectMapper.writeValueAsString(result)
    }

    private fun requireLogin() {
        check(securityService.isLogin()) {
            "未登录或登录已失效，请在 MCP 请求头中携带 db-sync-token"
        }
    }

    private fun requireAdmin() {
        this.requireLogin()
        check(securityService.hasRoleForCurrentUser(UserRole.ADMIN)) {
            "无权限调试脚本（需要管理员权限）"
        }
    }
}
