package com.kit.dbsync.web.service

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.web.support.oauth.OAuthPlatform
import org.springframework.cache.CacheManager
import org.springframework.cache.annotation.Cacheable
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service

private const val OAUTH_PLAFORM_CACHE_NAME = "config.oauth-platform"
private const val CONFIG_KEY = "oauth"
internal const val DEFAULT_APP_URL = "default"

@Service
class OAuthPlatformService(
    private val configService: ConfigService,
    private val cacheManager: CacheManager
) {

    /**
     * 获取OAuth平台
     */
    @Cacheable(cacheNames = [OAUTH_PLAFORM_CACHE_NAME], key = "#appUrl")
    fun getOAuthPlatform(appUrl: String = DEFAULT_APP_URL): OAuthPlatform {
        val config = configService.getConfig(null, CONFIG_KEY) ?: return OAuthPlatform.INVALID_PLATFORM
        val map = config.json ?: return OAuthPlatform.INVALID_PLATFORM
        val platform = MapUtil.getStr(map, "platform") ?: return OAuthPlatform.INVALID_PLATFORM
        val url = MapUtil.getStr(map, "url") ?: return OAuthPlatform.INVALID_PLATFORM
        val clientId = MapUtil.getStr(map, "clientId") ?: return OAuthPlatform.INVALID_PLATFORM
        val clientSecret = MapUtil.getStr(map, "clientSecret") ?: return OAuthPlatform.INVALID_PLATFORM
        val oauthCallbackUrlList =
            MapUtil.getStr(map, "callbackUrl")?.split('\n') ?: return OAuthPlatform.INVALID_PLATFORM
        if (oauthCallbackUrlList.isEmpty()) {
            return OAuthPlatform.INVALID_PLATFORM
        }
        val instance = OAuthPlatform.presetOAuthPlatformMap[platform] ?: return OAuthPlatform.INVALID_PLATFORM
        instance.url = url
        instance.clientId = clientId
        instance.clientSecret = clientSecret
        instance.oauthCallbackUrl = if (appUrl.isNotBlank() && appUrl != DEFAULT_APP_URL) {
            oauthCallbackUrlList.firstOrNull { it.startsWith(appUrl) } ?: oauthCallbackUrlList.first()
        } else oauthCallbackUrlList.first()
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