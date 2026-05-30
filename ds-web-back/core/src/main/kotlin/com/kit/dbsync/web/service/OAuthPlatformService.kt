package com.kit.dbsync.web.service

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.web.support.oauth.OAuthPlatform
import org.springframework.cache.CacheManager
import org.springframework.cache.annotation.Cacheable
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service

private const val OAUTH_PLAFORM_CACHE_NAME = "config.oauth-platform"
private const val CONFIG_KEY = "oauth"

@Service
class OAuthPlatformService(
    private val configService: ConfigService,
    private val cacheManager: CacheManager
) {

    /**
     * 获取OAuth平台
     */
    @Cacheable(cacheNames = [OAUTH_PLAFORM_CACHE_NAME])
    fun getOAuthPlatform(): OAuthPlatform? {
        val config = configService.getConfig(null, CONFIG_KEY) ?: return null
        val map = config.json ?: return null
        val platform = MapUtil.getStr(map, "platform") ?: return null
        val url = MapUtil.getStr(map, "url") ?: return null
        val clientId = MapUtil.getStr(map, "clientId") ?: return null
        val clientSecret = MapUtil.getStr(map, "clientSecret") ?: return null
        val oauthCallbackUrl = MapUtil.getStr(map, "callbackUrl") ?: return null
        val instance = OAuthPlatform.presetOAuthPlatformMap[platform] ?: return null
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
        if (event.config.item != CONFIG_KEY) {
            return
        }
        // 清除缓存
        cacheManager.getCache(OAUTH_PLAFORM_CACHE_NAME)?.clear()
    }
}