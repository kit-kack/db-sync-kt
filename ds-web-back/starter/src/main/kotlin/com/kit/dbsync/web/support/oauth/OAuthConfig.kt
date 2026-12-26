package com.kit.dbsync.web.support.oauth

/**
 * OAuth 平台配置。
 *
 * 授权地址、Token 地址、用户信息地址、scope 以及用户信息字段映射全部由后台「OAuth 认证」配置提供，
 * 不再为各平台单独提供实现类。
 */
data class OAuthConfig(
    val id: String,
    val platform: String,
    val enabled: Boolean = true,
    val iconId: String,
    val url: String,
    val authorizeUrl: String,
    val tokenUrl: String,
    val userInfoUrl: String,
    val clientId: String,
    val clientSecret: String,
    val callbackUrl: String,
    val scope: String,
    val userIdField: String,
    val usernameField: String,
    val realnameField: String,
    val avatarUrlField: String,
    val tokenRequestMode: String,
    val tokenResponseField: String,
    val clientIdField: String,
    val clientSecretField: String,
    val redirectUriField: String,
    val codeField: String,
    val authorizeResponseType: String,
)

data class OAuthUser(
    val id: String,
    val username: String,
    val realname: String,
    val accessToken: String,
    val avatarUrl: String,
)

/**
 * 按路径取 OAuth 平台返回的字符串字段，支持 `data.user.id` 这样的嵌套路径。
 *
 * Map 里缺失的字段直接 `get(...).toString()` 会得到字面量 "null"，之前头像就是这样被当成
 * 地址 "null" 去下载，导致没有头像的账号 OAuth 登录直接失败。null / 空白 / "null" 统一视为缺失。
 */
internal fun Map<String, Any?>.stringAtPath(path: String): String? {
    val normalizedPath = path.trim().trim('.')
    if (normalizedPath.isEmpty()) {
        return null
    }
    var current: Any? = this
    for (segment in normalizedPath.split('.')) {
        current = (current as? Map<*, *>)?.get(segment) ?: return null
    }
    val value = current?.toString()?.trim()
    return value?.takeIf { it.isNotEmpty() && it != "null" }
}
