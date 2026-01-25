package com.kit.dbsync.web.support.oauth


import com.kit.dbsync.web.model.ResourceMapper
import org.springframework.beans.factory.getBean
import org.springframework.context.ApplicationContext
import org.springframework.web.client.RestTemplate
import org.springframework.web.util.UriComponentsBuilder

abstract class OAuthPlatform(private val applicationContext: ApplicationContext) {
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
    abstract fun requestUserInfo(code: String,restTemplate: RestTemplate): OAuthUser

    protected val oauthCallbackUrl: String by lazy {
        val env = applicationContext.environment
        val host = env.getProperty("db-sync.oauth.host")
        if(host.isNullOrBlank()){
            ""
        }else{
            UriComponentsBuilder.fromUriString(host)
                .path("/api/oauth/callback")
                .toUriString()
        }
    }

    protected val clientId: String by lazy {
        val env = applicationContext.environment
        env.getProperty("db-sync.oauth.client_id") ?: ""
    }

    protected val clientSecret: String by lazy {
        val env = applicationContext.environment
        env.getProperty("db-sync.oauth.client_secret") ?: ""
    }

    protected val url : String by lazy {
        val env = applicationContext.environment
        env.getProperty("db-sync.oauth.url") ?: ""
    }

    private val resourceMapper by lazy {
        applicationContext.getBean<ResourceMapper>()
    }




}

data class OAuthUser(
    val id: String,
    val username: String,
    val realname: String,
    val accessToken: String,
    val avatarUrl: String,
)