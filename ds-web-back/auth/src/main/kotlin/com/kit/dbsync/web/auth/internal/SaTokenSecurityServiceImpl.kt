package com.kit.dbsync.web.auth.internal

import cn.dev33.satoken.secure.SaSecureUtil
import cn.dev33.satoken.stp.StpUtil
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserRole
import com.kit.dbsync.web.auth.UserRoleService
import org.springframework.beans.factory.getBean
import org.springframework.context.ApplicationContext
import org.springframework.stereotype.Service

/**
 * SaToken 安全服务实现
 */
@Service
internal class SaTokenSecurityServiceImpl(applicationContext: ApplicationContext) : SecurityService {

    private val userRoleService: UserRoleService by lazy { applicationContext.getBean<UserRoleService>() }
    /**
     * 检查当前用户是否有指定角色
     */
    override fun hasRoleForCurrentUser(role: UserRole): Boolean {
        val (username, oauthPlatform) = parseLoginId(StpUtil.getLoginIdAsString())
        val nowRole = userRoleService.getRole(username, oauthPlatform)
        return role.isScoped(nowRole)
    }

    /**
     * 获取当前登录用户名
     */
    override fun getNowUsername(): String {
        return parseLoginId(StpUtil.getLoginIdAsString()).first
    }

    override fun getNowOAuthPlatform(): String? {
        return parseLoginId(StpUtil.getLoginIdAsString()).second
    }

    /**
     * 获取当前用户是否登录
     */
    override fun isLogin(): Boolean {
        return StpUtil.isLogin()
    }

    /**
     * 获取当前登录用户token
     */
    override fun getNowToken(): String {
        return StpUtil.getTokenValue()
    }

    /**
     * 登录并返回token
     */
    override fun login(username: String, oauthPlatform: String?): String {
        StpUtil.login(encodeLoginId(username, oauthPlatform))
        return StpUtil.getTokenValue()
    }

    /**
     * 加密
     */
    override fun encrypt(token: String, salt: String?): String {
        return SaSecureUtil.sha256(SaSecureUtil.sha256(token) + salt)
    }

    private fun encodeLoginId(username: String, oauthPlatform: String?): String {
        return username + LOGIN_ID_SEPARATOR + oauthPlatform.orEmpty()
    }

    private fun parseLoginId(loginId: String): Pair<String, String?> {
        val parts = loginId.split(LOGIN_ID_SEPARATOR, limit = 2)
        val username = parts.first()
        val oauthPlatform = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        return username to oauthPlatform
    }

    private companion object {
        const val LOGIN_ID_SEPARATOR = "\u0001"
    }
}
