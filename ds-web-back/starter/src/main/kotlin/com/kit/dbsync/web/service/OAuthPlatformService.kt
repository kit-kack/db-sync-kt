package com.kit.dbsync.web.service

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.web.support.oauth.OAuthParam
import com.kit.dbsync.web.support.oauth.OAuthPlatform
import org.springframework.cache.CacheManager
import org.springframework.cache.annotation.Cacheable
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service

private const val OAUTH_PLATFORM_CACHE_NAME = "config.oauth-platform"
private const val CONFIG_KEY = "oauth"
internal const val DEFAULT_APP_URL = "default"


inline fun <A, B, C, D, E> ifAllNotNull(a: A?, b: B?,c: C?,d: D?, e: E?, block: (A, B, C, D, E) -> Unit) {
    if (a != null && b != null && c != null && d != null && e != null) block(a, b, c, d, e)
}

@Service
class OAuthPlatformService(
    private val configService: ConfigService,
    private val cacheManager: CacheManager
) {


    private fun buildOAuthParam(appUrl: String): OAuthParam ?{
        val config = configService.getConfig(CONFIG_KEY)
        if(config != null) {
            val map = config.json
            if(map != null) {
                ifAllNotNull(
                    MapUtil.getStr(map, "platform"),
                    MapUtil.getStr(map, "url"),
                    MapUtil.getStr(map, "clientId"),
                    MapUtil.getStr(map, "clientSecret"),
                    MapUtil.getStr(map, "callbackUrl")
                ){ platform,url,clientId,clientSecret,callbackUrl ->
                    val oauthCallbackUrlList = callbackUrl.split('\n').filter { it.isNotBlank() }

                    if(oauthCallbackUrlList.isNotEmpty()){

                        val callbackUrl = if (appUrl.isNotBlank() && appUrl != DEFAULT_APP_URL) {
                            oauthCallbackUrlList.firstOrNull { it.startsWith(appUrl) } ?: oauthCallbackUrlList.first()
                        } else oauthCallbackUrlList.first()

                        return OAuthParam(
                            clientId = clientId,
                            clientSecret = clientSecret,
                            callbackUrl = callbackUrl,
                            url = url,
                            platform = platform
                        )
                    }
                }
            }
        }

        return null
    }



    /**
     * 获取OAuth平台
     */
    @Cacheable(cacheNames = [OAUTH_PLATFORM_CACHE_NAME], key = "#appUrl")
    fun getOAuthPlatform(appUrl: String = DEFAULT_APP_URL): OAuthPlatform {
        val params = buildOAuthParam(appUrl) ?: return OAuthPlatform.INVALID_PLATFORM
        val helper = OAuthPlatform.PRESET_OAUTH_PLATFORM_LOOKUP_MAP[params.platform] ?: return OAuthPlatform.INVALID_PLATFORM
        return helper.createInstance(params)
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
        cacheManager.getCache(OAUTH_PLATFORM_CACHE_NAME)?.clear()
    }
}