// Created by kitkack on 2026/1/24.
package com.kit.dbsync.web.support.oauth

import com.kit.dbsync.core.utils.Search
import org.springframework.web.client.RestTemplate
import org.springframework.web.client.getForObject
import org.springframework.web.client.postForObject
import org.springframework.web.util.UriComponentsBuilder

@Search(["gitlab"])
@Suppress("DuplicatedCode", "unused")
internal class Gitlab(oAuthParam: OAuthParam) : OAuthPlatform(oAuthParam) {
    /**
     * 授权跳转地址（会出现在浏览器地址栏）
     *
     * 这里只带 client_id，不能带 client_secret——它会进浏览器历史、Referer、代理与平台访问日志。
     * 换 token 时才用 secret，见 [requestUserInfo]。
     */
    override val redirectUrl = try {
            UriComponentsBuilder.fromUriString(oAuthParam.url)
                .path("/oauth/authorize")
                .queryParam("client_id", oAuthParam.clientId)
                .queryParam("redirect_uri", oAuthParam.callbackUrl)
                .queryParam("response_type", "code")
                .queryParam("scope", "read_user")
                .build(true).toUriString()
        } catch (_: Exception) {
            ""
        }
    override val codeKey: String = "code"

    /**
     * 获取用户信息
     */
    override fun requestUserInfo(
        code: String,
        restTemplate: RestTemplate
    ): OAuthUser {
        val requestUrl = UriComponentsBuilder.fromUriString(oAuthParam.url)
            .path("/oauth/token")
            .queryParam("grant_type", "authorization_code")
            .queryParam("code", code)
            .queryParam("client_id", oAuthParam.clientId)
            .queryParam("client_secret", oAuthParam.clientSecret)
            .queryParam("redirect_uri", oAuthParam.callbackUrl)
            .build().toUriString()
        val tokenResponse: Map<String, Any?>? = restTemplate.postForObject<Map<String, Any?>>(requestUrl)
        val accessToken = tokenResponse?.stringOrNull("access_token") ?: error("授权码无效")
        val userInfoResponse: Map<String, Any?>? = restTemplate.getForObject<Map<String, Any?>>(
            UriComponentsBuilder.fromUriString(oAuthParam.url)
                .path("/api/v4/user")
                .queryParam("access_token", accessToken)
                .toUriString()
        )
        val userInfo = userInfoResponse ?: error("未获取到 GitLab 用户信息")

        val username = userInfo.stringOrNull("username") ?: error("GitLab 用户信息缺少 username")
        return OAuthUser(
            id = userInfo.stringOrNull("id") ?: error("GitLab 用户信息缺少 id"),
            username = username,
            realname = userInfo.stringOrNull("name") ?: username,
            accessToken = accessToken,
            avatarUrl = userInfo.stringOrNull("avatar_url") ?: "",
        )
    }

    companion object : OAuthPlatformHelper<Gitlab>(Gitlab::class) {
        /**
         * 创建OAuthPlatform实例
         */
        override fun createInstance(param: OAuthParam) = Gitlab(param)
    }
}
