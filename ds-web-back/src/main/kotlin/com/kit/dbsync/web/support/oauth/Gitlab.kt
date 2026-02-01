// Created by kitkack on 2026/1/24.
package com.kit.dbsync.web.support.oauth

import org.springframework.context.ApplicationContext
import org.springframework.stereotype.Component
import org.springframework.web.client.RestTemplate
import org.springframework.web.client.getForObject
import org.springframework.web.client.postForObject
import org.springframework.web.util.UriComponentsBuilder

@Component("oauth:gitlab")
@Suppress("DuplicatedCode")
class Gitlab(applicationContext: ApplicationContext) : OAuthPlatform(applicationContext) {
    override val redirectUrl: String by lazy {
        try {
            UriComponentsBuilder.fromUriString(this.url)
                .path("/oauth/authorize")
                .queryParam("client_id", this.clientId)
                .queryParam("client_secret", this.clientSecret)
                .queryParam("redirect_uri", this.oauthCallbackUrl)
                .queryParam("response_type", "code")
                .queryParam("scope","read_user")
                .build().toUriString()
        } catch (_: Exception) {
            ""
        }
    }
    override val codeKey: String = "code"

    /**
     * 获取用户信息
     */
    override fun requestUserInfo(
        code: String,
        restTemplate: RestTemplate
    ): OAuthUser {
        val requestUrl = UriComponentsBuilder.fromUriString(this.url)
            .path("/oauth/token")
            .queryParam("grant_type","authorization_code")
            .queryParam("code",code)
            .queryParam("client_id",this.clientId)
            .queryParam("client_secret",this.clientSecret)
            .queryParam("redirect_uri",this.oauthCallbackUrl)
            .build().toUriString()
        val response = restTemplate.postForObject<Map<String, Any>>(requestUrl)
        val accessToken = response["access_token"] ?: error("授权码无效")
        val userInfo = restTemplate.getForObject<Map<String, Any>>(
            UriComponentsBuilder.fromUriString(this.url)
                .path("/api/v4/user")
                .queryParam("access_token",accessToken)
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
}