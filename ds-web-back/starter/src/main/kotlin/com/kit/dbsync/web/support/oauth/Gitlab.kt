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
    override val redirectUrl = try {
            UriComponentsBuilder.fromUriString(oAuthParam.url)
                .path("/oauth/authorize")
                .queryParam("client_id", oAuthParam.clientId)
                .queryParam("client_secret", oAuthParam.clientSecret)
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
        val response = restTemplate.postForObject<Map<String, Any>>(requestUrl)
        val accessToken = response["access_token"] ?: error("授权码无效")
        val userInfo = restTemplate.getForObject<Map<String, Any>>(
            UriComponentsBuilder.fromUriString(oAuthParam.url)
                .path("/api/v4/user")
                .queryParam("access_token", accessToken)
                .toUriString()
        )

        return OAuthUser(
            id = userInfo["id"].toString(),
            username = userInfo["username"].toString(),
            realname = userInfo["name"].toString(),
            accessToken = accessToken.toString(),
            avatarUrl = userInfo["avatar_url"].toString(),
        )
    }

    companion object : OAuthPlatformHelper<Gitlab>(Gitlab::class) {
        /**
         * 创建OAuthPlatform实例
         */
        override fun createInstance(param: OAuthParam) = Gitlab(param)
    }
}