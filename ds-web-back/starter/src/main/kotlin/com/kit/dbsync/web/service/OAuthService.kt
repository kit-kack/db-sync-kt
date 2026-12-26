package com.kit.dbsync.web.service

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.web.support.oauth.OAuthConfig
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val CONFIG_KEY = "oauth"
internal const val DEFAULT_APP_URL = "default"
private const val STATE_TTL_MS = 10 * 60 * 1000L

private val logger = LoggerFactory.getLogger(OAuthService::class.java)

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
class OAuthService(
    private val configService: ConfigService,
) {
    /**
     * OAuth state 签名密钥仅在当前进程内有效；服务重启后未完成的 OAuth 回调需要重新发起。
     */
    private val stateSecret: String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(ByteArray(32).also { secureRandom.nextBytes(it) })

    data class OAuthPlatformVo(
        val id: String,
        val platform: String,
        val iconId: String,
    )

    private fun Map<String, Any?>.str(key: String): String =
        MapUtil.getStr(this, key)?.trim().orEmpty()

    private fun Map<String, Any?>.boolValue(key: String, default: Boolean): Boolean {
        val value = this[key] ?: return default
        return when (value) {
            is Boolean -> value
            is Number -> value.toInt() != 0
            is String ->
                when (value.trim().lowercase()) {
                    "true", "1" -> true
                    "false", "0" -> false
                    else -> default
                }
            else -> default
        }
    }

    private fun asStringMap(raw: Any?): Map<String, Any?>? {
        val map = raw as? Map<*, *> ?: return null
        return map.entries.associate { (key, value) -> key.toString() to value }
    }

    /**
     * 读取后台配置里的平台列表。
     *
     * 兼容改造前的单平台配置：整份配置直接是平台字段，没有 platforms 数组。
     */
    private fun readPlatformConfigs(): List<Map<String, Any?>> {
        val map = configService.getConfig(CONFIG_KEY)?.json ?: return emptyList()
        val platforms = map["platforms"]
        if (platforms is List<*>) {
            return platforms.mapNotNull { asStringMap(it) }
        }
        if (map.containsKey("platform") || map.containsKey("clientId")) {
            return listOf(map)
        }
        return emptyList()
    }

    private fun buildOAuthConfig(raw: Map<String, Any?>, appUrlKey: String): OAuthConfig? {
        val platform = raw.str("platform")
        val enabled = raw.boolValue("enabled", true)
        val id = raw.str("id").ifEmpty { platform }
        val iconId = raw.str("iconId")
        val url = raw.str("url")
        val clientId = raw.str("clientId")
        val clientSecret = raw.str("clientSecret")
        val callbackUrl = raw.str("callbackUrl")
        val authorizeUrl = raw.str("authorizeUrl")
        val tokenUrl = raw.str("tokenUrl")
        val userInfoUrl = raw.str("userInfoUrl")
        val scope = raw.str("scope")
        val userIdField = raw.str("userIdField").ifEmpty { "id" }
        val usernameField = raw.str("usernameField").ifEmpty { "login" }
        val realnameField = raw.str("realnameField").ifEmpty { "name" }
        val avatarUrlField = raw.str("avatarUrlField").ifEmpty { "avatar_url" }
        val tokenRequestMode = raw.str("tokenRequestMode").ifEmpty { "query" }
        val tokenResponseField = raw.str("tokenResponseField").ifEmpty { "access_token" }
        val clientIdField = raw.str("clientIdField").ifEmpty { "client_id" }
        val clientSecretField = raw.str("clientSecretField").ifEmpty { "client_secret" }
        val redirectUriField = raw.str("redirectUriField").ifEmpty { "redirect_uri" }
        val codeField = raw.str("codeField").ifEmpty { "code" }
        val authorizeResponseType =
            if (raw.containsKey("authorizeResponseType")) raw.str("authorizeResponseType") else "code"

        val missing = buildList {
            if (platform.isEmpty()) add("platform")
            if (authorizeUrl.isEmpty()) add("authorizeUrl")
            if (tokenUrl.isEmpty()) add("tokenUrl")
            if (clientId.isEmpty()) add("clientId")
            if (clientSecret.isEmpty()) add("clientSecret")
            if (callbackUrl.isEmpty()) add("callbackUrl")
        }
        if (missing.isNotEmpty()) {
            logger.warn(
                "OAuth 平台配置不完整{}，缺少 {}，当前不启用该平台",
                if (platform.isBlank()) "" else "（$platform）",
                missing.joinToString("/")
            )
            return null
        }

        val oauthCallbackUrlList = callbackUrl
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val resolvedCallbackUrl = resolveCallbackUrl(oauthCallbackUrlList, appUrlKey) ?: return null

        return OAuthConfig(
            id = id,
            platform = platform,
            enabled = enabled,
            iconId = iconId,
            url = url,
            authorizeUrl = authorizeUrl,
            tokenUrl = tokenUrl,
            userInfoUrl = userInfoUrl,
            clientId = clientId,
            clientSecret = clientSecret,
            callbackUrl = resolvedCallbackUrl,
            scope = scope,
            userIdField = userIdField,
            usernameField = usernameField,
            realnameField = realnameField,
            avatarUrlField = avatarUrlField,
            tokenRequestMode = tokenRequestMode,
            tokenResponseField = tokenResponseField,
            clientIdField = clientIdField,
            clientSecretField = clientSecretField,
            redirectUriField = redirectUriField,
            codeField = codeField,
            authorizeResponseType = authorizeResponseType,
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
     * 读取当前访问地址可用的 OAuth 平台配置列表；配置不完整或未匹配到回调地址的平台会被忽略。
     */
    fun getOAuthConfigs(
        appUrl: String = DEFAULT_APP_URL,
        includeDisabled: Boolean = false,
    ): List<OAuthConfig> {
        val appUrlKey = normalizeAppUrlKey(appUrl)
        val seenIds = hashSetOf<String>()
        return readPlatformConfigs().mapNotNull { raw ->
            val config = buildOAuthConfig(raw, appUrlKey) ?: return@mapNotNull null
            if (!includeDisabled && !config.enabled) {
                return@mapNotNull null
            }
            if (!seenIds.add(config.id)) {
                logger.warn("OAuth 平台配置存在重复的平台 ID：{}，已忽略重复项", config.id)
                return@mapNotNull null
            }
            config
        }
    }

    /**
     * 登录页展示的 OAuth 平台列表。
     *
     * 按当前访问地址过滤，只返回回调地址已登记在当前地址下的平台。
     */
    fun getOAuthPlatforms(appUrl: String = DEFAULT_APP_URL): List<OAuthPlatformVo> {
        return getOAuthConfigs(appUrl).map {
            OAuthPlatformVo(id = it.id, platform = it.platform, iconId = it.iconId)
        }
    }

    /**
     * 全部已配置完成的 OAuth 平台目录（不按当前访问地址过滤），用于用户列表/当前用户展示登录方式。
     */
    fun getOAuthPlatformCatalog(): List<OAuthPlatformVo> {
        return getOAuthConfigs(DEFAULT_APP_URL, includeDisabled = true).map {
            OAuthPlatformVo(id = it.id, platform = it.platform, iconId = it.iconId)
        }
    }

    /**
     * 按平台 ID 取配置；平台 ID 为空时仅在只配置了一个平台的情况下返回该平台（兼容旧链接）。
     */
    fun getOAuthConfig(platformId: String?, appUrl: String = DEFAULT_APP_URL): OAuthConfig? {
        val configs = getOAuthConfigs(appUrl)
        val id = platformId?.trim().orEmpty()
        if (id.isEmpty()) {
            return configs.singleOrNull()
        }
        return configs.firstOrNull { it.id == id }
    }

    /**
     * 生成带平台 ID 的随机 state（平台 ID + 随机串 + 时间戳 + HMAC 签名），
     * 用于在发起授权与回调之间传递平台选择并校验回调来源。
     */
    fun createState(platformId: String): String {
        val nonceBytes = ByteArray(16).also { secureRandom.nextBytes(it) }
        val nonce = stateBase64Encoder.encodeToString(nonceBytes)
        val platformPart = stateBase64Encoder.encodeToString(platformId.toByteArray(Charsets.UTF_8))
        val payload = "$platformPart.$nonce.${System.currentTimeMillis()}"
        return "$payload.${signStatePayload(payload)}"
    }

    /**
     * 校验 state 签名与有效期，并取出平台 ID；无效或过期时返回 null。
     */
    fun parseStatePlatformId(state: String?): String? {
        val raw = state?.trim().orEmpty()
        val parts = raw.split('.')
        if (parts.size != 4) {
            return null
        }
        val payload = "${parts[0]}.${parts[1]}.${parts[2]}"
        val expectedSignature = signStatePayload(payload)
        if (!MessageDigest.isEqual(
                expectedSignature.toByteArray(Charsets.UTF_8),
                parts[3].toByteArray(Charsets.UTF_8),
            )
        ) {
            return null
        }
        val timestamp = parts[2].toLongOrNull() ?: return null
        val now = System.currentTimeMillis()
        if (now - timestamp > STATE_TTL_MS || timestamp > now + 60_000L) {
            return null
        }
        return try {
            String(stateBase64Decoder.decode(parts[0]), Charsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /**
     * 回调时按签名 state 校验并取回对应的平台配置。
     */
    fun getOAuthConfigByState(state: String?, appUrl: String = DEFAULT_APP_URL): OAuthConfig? {
        val platformId = parseStatePlatformId(state) ?: return null
        return getOAuthConfig(platformId, appUrl)
    }

    private fun signStatePayload(payload: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(stateSecret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return stateBase64Encoder.encodeToString(mac.doFinal(payload.toByteArray(Charsets.UTF_8)))
    }

    private companion object {
        val secureRandom = SecureRandom()
        val stateBase64Encoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
        val stateBase64Decoder: Base64.Decoder = Base64.getUrlDecoder()
    }
}
