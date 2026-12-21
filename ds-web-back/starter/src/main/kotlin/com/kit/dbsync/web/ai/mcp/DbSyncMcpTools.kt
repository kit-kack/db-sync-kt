package com.kit.dbsync.web.ai.mcp

import com.fasterxml.jackson.databind.ObjectMapper
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.service.SceneService
import org.springframework.ai.tool.annotation.Tool
import org.springframework.ai.tool.annotation.ToolParam
import org.springframework.stereotype.Component

/**
 * 数据库同步平台 MCP 工具
 *
 * 复用现有 Service 与权限校验，所有工具要求当前请求已登录
 * （MCP 请求头携带 db-sync-token），并按当前用户角色/场景权限返回数据。
 */
@Component
class DbSyncMcpTools(
    private val sceneService: SceneService,
    private val securityService: SecurityService,
    private val objectMapper: ObjectMapper,
) {

    @Tool(
        name = "list_scenes",
        description = "列出当前登录用户可访问的数据库同步场景（场景 id、名称、分组、访问策略、是否可编辑）。",
    )
    fun listScenes(): String {
        this.requireLogin()
        val scenes = sceneService.listAllForCurrentUser().map { scene ->
            linkedMapOf(
                "id" to scene.id,
                "name" to scene.name,
                "groupName" to scene.groupName,
                "policy" to scene.policy,
                "canEdit" to scene.canEdit,
            )
        }
        return objectMapper.writeValueAsString(scenes)
    }

    @Tool(
        name = "get_scene_detail",
        description = "获取指定场景的 YAML 配置内容。",
    )
    fun getSceneDetail(
        @ToolParam(description = "场景 id，可通过 list_scenes 获取")
        sceneId: String,
    ): String {
        this.requireLogin()
        val scene = sceneService.detail(sceneId, false)
        return scene.configuration.orEmpty()
    }

    private fun requireLogin() {
        check(securityService.isLogin()) {
            "未登录或登录已失效，请在 MCP 请求头中携带 db-sync-token"
        }
    }
}
