package com.kit.dbsync.web.service

import com.kit.dbsync.web.auth.SecurityService
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.util.concurrent.ConcurrentHashMap

/**
 * 场景页面在线访问用户追踪
 */
@Service
class SceneVisitService(
    private val securityService: SecurityService,
    private val userService: UserService,
) {

    data class VisitorInfo(
        val username: String,
        val realname: String?,
        val avatarUrl: String?,
        val ip: String,
        val lastActiveAt: Long,
    )

    data class VisitInfo(
        val currentIp: String,
        val visitors: List<VisitorInfo>,
    )

    companion object {
        private const val TIMEOUT_MS = 10_000L
    }

    private val sceneVisitors = ConcurrentHashMap<String, ConcurrentHashMap<String, VisitorInfo>>()

    /**
     * 记录当前用户从指定 IP 访问指定场景的指定模块，并返回该场景模块的在线访问用户列表
     */
    fun visit(sceneId: String, module: String, ip: String): VisitInfo {
        val username = securityService.getNowUsername()
        val user = userService.getCurrentUser(username, securityService.getNowOAuthPlatform())
        val now = System.currentTimeMillis()
        val compositeKey = "$sceneId:$module"
        val key = "${user.username}@$ip"
        val visitors = sceneVisitors.computeIfAbsent(compositeKey) { ConcurrentHashMap() }
        visitors[key] = VisitorInfo(
            username = user.username!!,
            realname = user.realname,
            avatarUrl = user.avatarUrl,
            ip = ip,
            lastActiveAt = now,
        )
        return VisitInfo(
            currentIp = ip,
            visitors = visitors.values.filter { now - it.lastActiveAt <= TIMEOUT_MS }
        )
    }

    /**
     * 清理超时未活跃的访问记录
     */
    @Scheduled(fixedRate = TIMEOUT_MS)
    fun cleanup() {
        val now = System.currentTimeMillis()
        sceneVisitors.forEach { (_, visitors) ->
            visitors.entries.removeIf { now - it.value.lastActiveAt > TIMEOUT_MS }
        }
        sceneVisitors.entries.removeIf { it.value.isEmpty() }
    }
}
