package com.kit.dbsync.web.support.oauth

import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.web.client.RestTemplate
import org.springframework.web.client.getForObject
import org.springframework.web.client.postForObject
import org.springframework.web.util.UriComponentsBuilder

/**
 * 配置驱动的通用 OAuth 客户端（授权码模式）。
 *
 * 各平台的授权地址、Token 地址、用户信息地址、请求参数名与用户字段映射全部来自 [OAuthConfig]，
 * 不再为每个平台提供子类实现。
 */
class OAuthClient(private val config: OAuthConfig, private val state: String = "") {

    /**
     * 授权跳转地址（会出现在浏览器地址栏）
     *
     * 这里只带 client_id（参数名可配置），不能带 client_secret——它会进浏览器历史、Referer、
     * 代理与平台访问日志。换 token 时才用 secret，见 [requestUserInfo]。
     */
    val redirectUrl: String = try {
        val builder = UriComponentsBuilder.fromUriString(config.authorizeUrl)
            .queryParam(config.clientIdField, config.clientId)
            .queryParam(config.redirectUriField, config.callbackUrl)
        if (config.authorizeResponseType.isNotBlank()) {
            builder.queryParam("response_type", config.authorizeResponseType)
        }
        if (state.isNotBlank()) {
            builder.queryParam("state", state)
        }
        if (config.scope.isNotBlank()) {
            builder.queryParam("scope", config.scope)
        }
        builder.build().encode().toUriString()
    } catch (_: Exception) {
        ""
    }

    /**
     * 用授权码换取令牌，再按配置读取用户信息：
     * - 配置了 userInfoUrl 时，携带 access_token 查询参数请求该地址；
     * - 未配置 userInfoUrl 时，直接从 Token 响应中按字段路径映射用户信息。
     */
    fun requestUserInfo(code: String, restTemplate: RestTemplate): OAuthUser {
        val tokenResponse: Map<String, Any?>? = if (config.tokenRequestMode.equals("json", ignoreCase = true)) {
            val headers = HttpHeaders()
            headers.contentType = MediaType.APPLICATION_JSON
            headers.accept = listOf(MediaType.APPLICATION_JSON)
            val body = linkedMapOf(
                config.clientIdField to config.clientId,
                config.clientSecretField to config.clientSecret,
                config.codeField to code,
            )
            restTemplate.postForObject<Map<String, Any?>>(
                config.tokenUrl,
                HttpEntity(body, headers),
            )
        } else {
            val tokenUrl = UriComponentsBuilder.fromUriString(config.tokenUrl)
                .queryParam("grant_type", "authorization_code")
                .queryParam(config.codeField, code)
                .queryParam(config.clientIdField, config.clientId)
                .queryParam(config.clientSecretField, config.clientSecret)
                .queryParam(config.redirectUriField, config.callbackUrl)
                .build().encode().toUriString()
            val headers = HttpHeaders()
            headers.accept = listOf(MediaType.APPLICATION_JSON)
            restTemplate.postForObject<Map<String, Any?>>(
                tokenUrl,
                HttpEntity<Any>(headers),
            )
        }
        val accessToken = tokenResponse?.stringAtPath(config.tokenResponseField)
            ?: error(
                tokenResponse?.stringAtPath("message")
                    ?: tokenResponse?.stringAtPath("error_description")
                    ?: "授权码无效"
            )
        val userInfo = if (config.userInfoUrl.isBlank()) {
            tokenResponse
        } else {
            val userInfoResponse: Map<String, Any?>? = restTemplate.getForObject(
                UriComponentsBuilder.fromUriString(config.userInfoUrl)
                    .queryParam("access_token", accessToken)
                    .build().encode().toUriString()
            )
            userInfoResponse
        } ?: error("未获取到 ${config.platform} 用户信息")

        val username = userInfo.stringAtPath(config.usernameField)
            ?: error("${config.platform} 用户信息缺少用户名字段 ${config.usernameField}")
        return OAuthUser(
            id = userInfo.stringAtPath(config.userIdField)
                ?: error("${config.platform} 用户信息缺少用户ID字段 ${config.userIdField}"),
            username = username,
            realname = userInfo.stringAtPath(config.realnameField) ?: username,
            accessToken = accessToken,
            avatarUrl = userInfo.stringAtPath(config.avatarUrlField) ?: "",
        )
    }
}
