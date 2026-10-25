package com.kit.dbsync.web.service

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.web.support.oauth.OAuthParam
import com.kit.dbsync.web.support.oauth.OAuthPlatform
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.cache.CacheManager
import org.springframework.cache.annotation.Cacheable
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service
import java.net.URI

private const val OAUTH_PLATFORM_CACHE_NAME = "config.oauth-platform"
private const val CONFIG_KEY = "oauth"
internal const val DEFAULT_APP_URL = "default"

private val logger = LoggerFactory.getLogger(OAuthPlatformService::class.java)

/**
 * 把 appUrl 规范化为统一的匹配键 / 缓存键：host[:port]（小写，去掉协议与路径）。
 *
 * 发起授权走 `/api/oauth?appUrl=...`，拿到的是浏览器里的完整地址（含协议）；
 * 回调只能从请求头拿到 Host（无协议）。两者必须归一到同一个键，否则会生成两份
 * OAuth 配置实例，回调换 token 用的 redirect_uri 与发起授权时不一致，OAuth 平台会报
 * invalid_grant / redirect_uri 不匹配。
 */
internal fun normalizeAppUrlKey(appUrl: String?): String {
    val raw = appUrl?.trim().orEmpty()
    if (raw.isEmpty() || raw == DEFAULT_APP_URL) {
        return DEFAULT_APP_URL
    }
    return try {
        val uri = URI(if (raw.contains("://")) raw else "http://$raw")
        val host = uri.host?.lowercase()
        if (host.isNullOrBlank()) {
            DEFAULT_APP_URL
        } else {
            // 默认端口（http:80 / https:443）与省略端口视为同一个地址
            val defaultPort = when (uri.scheme?.lowercase()) {
                "http" -> 80
                "https" -> 443
                else -> -1
            }
            val port = uri.port
            if (port > 0 && port != defaultPort) "$host:$port" else host
        }
    } catch (_: Exception) {
        DEFAULT_APP_URL
    }
}

/**
 * 从回调请求里取出与 [normalizeAppUrlKey] 同口径的键。
 *
 * 反向代理部署时要确保透传 Host 头，否则这里取到的是内网地址，匹配不到配置里的回调地址。
 */
internal fun resolveRequestAppUrlKey(request: HttpServletRequest): String {
    val host = request.getHeader("host")?.trim().orEmpty()
    if (host.isNotEmpty()) {
        return normalizeAppUrlKey(host)
    }
    val port = request.serverPort
    val fallback =
        if (port > 0 && port != 80 && port != 443) "${request.serverName}:$port" else request.serverName
    return normalizeAppUrlKey(fallback)
}

@Service
class OAuthPlatformService(
    private val configService: ConfigService,
    private val cacheManager: CacheManager
) {


    private fun buildOAuthParam(appUrlKey: String): OAuthParam? {
        val map = configService.getConfig(CONFIG_KEY)?.json ?: return null
        val platform = MapUtil.getStr(map, "platform")?.trim().orEmpty()
        val url = MapUtil.getStr(map, "url")?.trim().orEmpty()
        val clientId = MapUtil.getStr(map, "clientId")?.trim().orEmpty()
        val clientSecret = MapUtil.getStr(map, "clientSecret")?.trim().orEmpty()
        val callbackUrl = MapUtil.getStr(map, "callbackUrl")?.trim().orEmpty()

        if (platform.isEmpty() || url.isEmpty() || clientId.isEmpty() ||
            clientSecret.isEmpty() || callbackUrl.isEmpty()
        ) {
            logger.warn("OAuth 配置不完整（platform/url/clientId/clientSecret/callbackUrl 需全部填写），当前不启用 OAuth 登录")
            return null
        }

        val oauthCallbackUrlList = callbackUrl
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val resolvedCallbackUrl = resolveCallbackUrl(oauthCallbackUrlList, appUrlKey) ?: return null

        return OAuthParam(
            clientId = clientId,
            clientSecret = clientSecret,
            callbackUrl = resolvedCallbackUrl,
            url = url,
            platform = platform
        )
    }

    /**
     * 选出与当前访问地址匹配的回调地址。
     *
     * 只有「只配了一条」或「来源未知」时才允许取第一条；配了多条又匹配不上时必须失败，
     * 不再像以前那样静默回退到第一条——那会让 redirect_uri 指向一个和浏览器地址无关的
     * 主机，登录必然失败且看不出原因。
     */
    private fun resolveCallbackUrl(candidates: List<String>, appUrlKey: String): String? {
        if (candidates.isEmpty()) {
            return null
        }
        if (candidates.size == 1 || appUrlKey == DEFAULT_APP_URL) {
            return candidates.first()
        }
        val matched = candidates.firstOrNull { normalizeAppUrlKey(it) == appUrlKey }
        if (matched == null) {
            logger.warn(
                "未找到与当前访问地址 {} 匹配的 OAuth 回调地址，请在「OAuth 认证」配置的回调地址中补充该地址。现有配置：{}",
                appUrlKey,
                candidates.joinToString(" , ")
            )
        }
        return matched
    }



    /**
     * 获取OAuth平台
     *
     * 缓存键直接取 appUrl，因此调用方必须传入 [normalizeAppUrlKey] 归一后的值：
     * `/api/oauth`（完整地址）与 `/api/oauth/callback`（仅 Host）要落到同一个键，
     * 才会命中同一份配置实例，回调换 token 用的 redirect_uri 才和发起授权时一致。
     */
    @Cacheable(cacheNames = [OAUTH_PLATFORM_CACHE_NAME], key = "#appUrl")
    fun getOAuthPlatform(appUrl: String = DEFAULT_APP_URL): OAuthPlatform {
        val params = buildOAuthParam(normalizeAppUrlKey(appUrl)) ?: return OAuthPlatform.INVALID_PLATFORM
        val helper = OAuthPlatform.PRESET_OAUTH_PLATFORM_LOOKUP_MAP[params.platform]
            ?: return OAuthPlatform.INVALID_PLATFORM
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
