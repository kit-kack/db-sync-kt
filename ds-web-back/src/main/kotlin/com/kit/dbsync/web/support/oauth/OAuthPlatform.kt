package com.kit.dbsync.web.support.oauth


import com.kit.dbsync.core.utils.ClassScanHelper
import org.springframework.web.client.RestTemplate
import kotlin.reflect.full.createInstance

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


    companion object {
        @Suppress("UNCHECKED_CAST")
        val presetOAuthPlatformMap by lazy {
            ClassScanHelper.scan(OAuthPlatform::class.java, OAuthPlatform::class.java.packageName) {
                try {
                    it.createInstance() as OAuthPlatform
                } catch (_: Exception) {
                    error("OAuthPlatform实现类必须提供无参构造函数")
                }
            }.first
        }
    }
}

data class OAuthUser(
    val id: String,
    val username: String,
    val realname: String,
    val accessToken: String,
    val avatarUrl: String,
)