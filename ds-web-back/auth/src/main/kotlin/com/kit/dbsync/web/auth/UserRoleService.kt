package com.kit.dbsync.web.auth

/**
 * 用户获取角色接口
 */
interface UserRoleService {
    /**
     * 根据用户名和 OAuth 平台获取角色
     */
    fun getRole(username: String, oauthPlatform: String? = null): String?
}
