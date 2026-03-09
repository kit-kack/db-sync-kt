package com.kit.dbsync.web.support.oauth


import org.springframework.web.client.RestTemplate

abstract class OAuthPlatform {
    /**
     * 授权跳转地址
     */
    abstract val redirectUrl: String

    /**
     * 授权码字段名称
     */
    abstract val codeKey: String

    /**
     * 获取用户信息
     */
    abstract fun requestUserInfo(code: String, restTemplate: RestTemplate): OAuthUser


    @Volatile
    internal var clientId: String = ""

    @Volatile
    internal var clientSecret: String = ""

    @Volatile
    internal var url: String = ""

    @Volatile
    internal var oauthCallbackUrl: String = ""

    @Volatile
    internal var platformName: String = ""


}

data class OAuthUser(
    val id: String,
    val username: String,
    val realname: String,
    val accessToken: String,
    val avatarUrl: String,
)