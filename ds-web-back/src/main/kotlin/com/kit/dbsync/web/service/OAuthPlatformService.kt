package com.kit.dbsync.web.service

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.core.utils.ClassScanHelper
import com.kit.dbsync.web.support.oauth.OAuthPlatform
import org.springframework.cache.CacheManager
import org.springframework.cache.annotation.Cacheable
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service
import kotlin.reflect.full.createInstance

private const val OAUTH_PLAFORM_CACHE_NAME = "config.oauth-platform"
private const val CONFIG_KEY = "oauth"

@Service
class OAuthPlatformService(
    private val configService: ConfigService,
    private val cacheManager: CacheManager
) {


    @Suppress("UNCHECKED_CAST")
    private val presetOAuthPlatformLookupMap by lazy {
        ClassScanHelper.scan(OAuthPlatform::class.java, OAuthPlatform::class.java.packageName) {
            try {
                it.createInstance() as OAuthPlatform
            } catch (_: Exception) {
                error("OAuthPlatform实现类必须提供无参构造函数")
            }
        }.first
    }

    /**
     * 获取OAuth平台
     */
    @Cacheable(cacheNames = [OAUTH_PLAFORM_CACHE_NAME])
    fun getOAuthPlatform(): OAuthPlatform? {
        val config = configService.getConfig(CONFIG_KEY) ?: return null
        val map = config.json ?: return null
        val platform = MapUtil.getStr(map, "platform") ?: return null
        val url = MapUtil.getStr(map, "url") ?: return null
        val clientId = MapUtil.getStr(map, "clientId") ?: return null
        val clientSecret = MapUtil.getStr(map, "clientSecret") ?: return null
        val oauthCallbackUrl = MapUtil.getStr(map, "callbackUrl") ?: return null
        val instance = presetOAuthPlatformLookupMap[platform] ?: return null
        instance.url = url
        instance.clientId = clientId
        instance.clientSecret = clientSecret
        instance.oauthCallbackUrl = oauthCallbackUrl
        instance.platformName = platform
        return instance
    }


    /**
     * 对应OAuth配置变动时需要清除上面方法的缓存
     */
    @EventListener(ConfigRefreshEvent::class)
    fun clearCache(event: ConfigRefreshEvent) {
        if (event.item != CONFIG_KEY) {
            return
        }
        // 清除缓存
        cacheManager.getCache(OAUTH_PLAFORM_CACHE_NAME)?.clear()
    }
}