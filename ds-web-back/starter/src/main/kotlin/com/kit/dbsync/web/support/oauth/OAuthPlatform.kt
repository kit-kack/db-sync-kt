package com.kit.dbsync.web.support.oauth



import com.kit.dbsync.core.utils.ClassScanHelper
import org.springframework.web.client.RestTemplate
import kotlin.reflect.KClass
import kotlin.reflect.full.companionObject
import kotlin.reflect.full.companionObjectInstance
import kotlin.reflect.full.isSubclassOf

abstract class OAuthPlatform(val oAuthParam: OAuthParam) {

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


    fun isValid(): Boolean {
        return this !== INVALID_PLATFORM
    }

    inline fun <T> doSafeGet(invoke: OAuthPlatform.() -> T): T? {
        if (!this.isValid()) {
            return null
        }
        return invoke(this)
    }


    companion object {
        val PRESET_OAUTH_PLATFORM_LOOKUP_MAP by lazy {
            ClassScanHelper.scan(OAuthPlatform::class.java, OAuthPlatform::class.java.packageName) {
                resolveOAuthPlatformHelper(it)
            }
        }
        val INVALID_PLATFORM = object : OAuthPlatform(OAuthParam.EMPTY) {
            /**
             * 授权跳转地址
             */
            override val redirectUrl: String
                get() = error("invalid platform")

            /**
             * 授权码字段名称
             */
            override val codeKey: String
                get() = error("invalid platform")

            /**
             * 获取用户信息
             */
            override fun requestUserInfo(
                code: String,
                restTemplate: RestTemplate
            ): OAuthUser {
                error("invalid platform")
            }
        }


        /**
         * 解析OAuthPlatformHelper类
         */
        private fun resolveOAuthPlatformHelper(ruleClass: KClass<*>): OAuthPlatformHelper<*> {
            // 获取内部的companion
            val companion = ruleClass.companionObject
            require(companion != null && companion.isSubclassOf(OAuthPlatformHelper::class)) {
                "规则类${ruleClass.qualifiedName}的companion对象不是OAuthPlatformHelper的子类"
            }
            return ruleClass.companionObjectInstance as OAuthPlatformHelper<*>
        }
    }
}


abstract class OAuthPlatformHelper<T : OAuthPlatform>(private val clazz: KClass<T>) {

    /**
     * 创建OAuthPlatform实例
     */
    abstract fun createInstance(param: OAuthParam): T

}


data class OAuthParam(
    val clientId: String,
    val clientSecret: String,
    val url: String,
    val callbackUrl: String,
    val platform: String
){
    companion object{
        val EMPTY = OAuthParam("","","","","")
    }
}

data class OAuthUser(
    val id: String,
    val username: String,
    val realname: String,
    val accessToken: String,
    val avatarUrl: String,
)

/**
 * 取 OAuth 平台返回的字符串字段。
 *
 * Map 里缺失的字段直接 `get(...).toString()` 会得到字面量 "null"，之前头像就是这样被当成
 * 地址 "null" 去下载，导致没有头像的账号 OAuth 登录直接失败。null / 空白 / "null" 统一视为缺失。
 */
internal fun Map<String, Any?>.stringOrNull(key: String): String? {
    val value = this[key]?.toString()?.trim()
    return value?.takeIf { it.isNotEmpty() && it != "null" }
}