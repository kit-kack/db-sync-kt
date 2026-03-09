// Created by kitkack on 2025/10/25.
package com.kit.dbsync.web.support


import cn.dev33.satoken.secure.SaSecureUtil
import com.aventrix.jnanoid.jnanoid.NanoIdUtils
import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import java.util.*


object WebMisc {
    /**
     * 获取全局uuid
     */
    fun globalId() = UUID.randomUUID().toString().replace("-", "")

    /**
     * 生成nanoid
     */
    fun nanoid(): String {
        return NanoIdUtils.randomNanoId()
    }

    /**
     * 获取当前请求
     */
    fun getCurrentRequest(): HttpServletRequest =
        (RequestContextHolder.currentRequestAttributes() as ServletRequestAttributes).request


    /**
     * 获取当前请求ip地址
     */
    fun getCurrentIpAddr(): String {
        val request = getCurrentRequest()
        var ip = request.getHeader("x-forwarded-for").checkValidIp()
            ?: request.getHeader("X-Real-IP").checkValidIp()
            ?: request.getHeader("X-Real-IP").checkValidIp()
            ?: request.getHeader("http_client_ip").checkValidIp()
            ?: request.remoteAddr.checkValidIp()
            ?: request.getHeader("Proxy-Client-IP").checkValidIp()
            ?: request.getHeader("WL-Proxy-Client-IP").checkValidIp()
            ?: request.getHeader("HTTP_X_FORWARDED_FOR").checkValidIp()
        if (ip != null && ip.indexOf(",") != -1) {
            ip = ip.substring(ip.lastIndexOf(",") + 1, ip.length).trim()
        }
        return ip ?: "unknown"
    }


    /**
     * 加密
     */
    fun encrypt(token: String, salt: String?): String {
        return SaSecureUtil.sha256(SaSecureUtil.sha256(token) + salt)
    }


    /**
     * 生成脚本唯一id
     */
    internal fun genUniqueScriptId(sceneId: String, domain: String? = null, lookup: String? = null): String {
        return "${sceneId}:${if (domain != null) "$domain:" else ""}${if (lookup != null) "$lookup:" else ""}"
    }
}


private fun String?.checkValidIp(): String? {
    if (!this.isNullOrBlank() && "unknown" != this.lowercase()) {
        return this
    }
    return null
}