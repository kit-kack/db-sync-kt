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
        val nowRole = userRoleService.getRole(StpUtil.getLoginIdAsString())
        return role.isScoped(nowRole)
    }

    /**
     * 获取当前登录用户名
     */
    override fun getNowUsername(): String {
        return StpUtil.getLoginIdAsString()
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
    override fun login(username: String): String {
        StpUtil.login(username)
        return StpUtil.getTokenValue()
    }

    /**
     * 加密
     */
    override fun encrypt(token: String, salt: String?): String {
        return SaSecureUtil.sha256(SaSecureUtil.sha256(token) + salt)
    }
}