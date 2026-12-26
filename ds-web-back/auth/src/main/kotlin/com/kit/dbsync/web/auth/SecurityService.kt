package com.kit.dbsync.web.auth

/**
 * 安全抽血服务
 */
interface SecurityService {
    /**
     * 检查当前用户是否有指定角色
     */
    fun hasRoleForCurrentUser(role: UserRole): Boolean

    /**
     * 获取当前用户是否登录
     */
    fun isLogin(): Boolean

    /**
     * 获取当前登录用户名
     */
    fun getNowUsername(): String

    /**
     * 获取当前登录用户token
     */
    fun getNowToken(): String


    /**
     * 登录并返回token
     */
    fun login(username: String, oauthPlatform: String? = null): String

    /**
     * 获取当前登录账号的 OAuth 平台标识；本地登录返回 null
     */
    fun getNowOAuthPlatform(): String?


    /**
     * 加密
     */
    fun encrypt(token: String, salt: String?): String
}
