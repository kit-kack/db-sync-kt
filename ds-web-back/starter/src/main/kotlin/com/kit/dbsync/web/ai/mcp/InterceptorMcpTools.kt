package com.kit.dbsync.web.ai.mcp

import com.fasterxml.jackson.databind.ObjectMapper
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserRole
import com.kit.dbsync.web.service.DbSyncInterceptorService
import org.springframework.ai.tool.annotation.Tool
import org.springframework.ai.tool.annotation.ToolParam
import org.springframework.stereotype.Component

/**
 * 拦截器配置 MCP 工具集
 *
 * 提供拦截器选项查询（普通用户）与拦截器配置列表/详情/保存/删除/排序（管理员），
 * 权限与 /api/db-sync-interceptor 接口保持一致。
 */
@Component
class InterceptorMcpTools(
    private val dbSyncInterceptorService: DbSyncInterceptorService,
    private val securityService: SecurityService,
    private val objectMapper: ObjectMapper,
) {

    @Tool(
        name = "list_interceptor_options",
        description = "列出可选用的拦截器选项（名称、说明、参数定义，不含脚本代码），供场景配置选择拦截器。",
    )
    fun listInterceptorOptions(): String {
        this.requireUser()
        return objectMapper.writeValueAsString(dbSyncInterceptorService.listOptions())
    }

    @Tool(
        name = "list_interceptors",
        description = "列出全部拦截器配置（含名称、描述、排序、参数定义与各脚本槽位代码），仅管理员可用。",
    )
    fun listInterceptors(): String {
        this.requireAdmin()
        return objectMapper.writeValueAsString(dbSyncInterceptorService.list())
    }

    @Tool(
        name = "get_interceptor",
        description = "按名称获取单个拦截器配置详情（含脚本代码），仅管理员可用。",
    )
    fun getInterceptor(
        @ToolParam(description = "拦截器名称")
        name: String,
    ): String {
        this.requireAdmin()
        val interceptor = dbSyncInterceptorService.list().firstOrNull { it.name == name }
            ?: throw IllegalArgumentException("拦截器配置不存在: $name")
        return objectMapper.writeValueAsString(interceptor)
    }

    private fun requireLogin() {
        check(securityService.isLogin()) {
            "未登录或登录已失效，请在 MCP 请求头中携带 db-sync-token"
        }
    }

    private fun requireUser() {
        this.requireLogin()
        check(securityService.hasRoleForCurrentUser(UserRole.USER)) {
            "当前用户已被禁用，无权限操作"
        }
    }

    private fun requireAdmin() {
        this.requireLogin()
        check(securityService.hasRoleForCurrentUser(UserRole.ADMIN)) {
            "无权限操作拦截器配置（需要管理员权限）"
        }
    }
}
