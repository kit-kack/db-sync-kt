// Created by kitkack on 2025/10/25.
package com.kit.dbsync.web.support


import com.kit.dbsync.core.utils.requireNotBlank
import com.kit.dbsync.web.configuration.DB_SYNC_SESSION_KEY
import jakarta.servlet.http.Cookie
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import java.time.Duration
import java.util.*


object WebMisc {
    /**
     * 获取全局uuid
     */
    fun globalId() = UUID.randomUUID().toString().replace("-", "")

    /**
     * 获取当前请求
     */
    fun getCurrentRequest(): HttpServletRequest = (RequestContextHolder.currentRequestAttributes() as ServletRequestAttributes).request

    /**
     * 获取请求session id
     */
    fun getRequestSessionId(request: HttpServletRequest): String? {
        // 1.先从cookie中获取
        if(request.cookies != null){
            val sessionIdCookie = request.cookies.firstOrNull { cookie -> cookie.name == DB_SYNC_SESSION_KEY }
            if(sessionIdCookie != null && !sessionIdCookie.value.isNullOrBlank()){
                return sessionIdCookie.value
            }
        }
        // 2.再从attribute中获取
        val sessionId = request.getAttribute(DB_SYNC_SESSION_KEY)
        if(sessionId is String){
            return sessionId
        }
        return null
    }

    /**
     * 获取当前session id
     */
    fun getCurrentSessionId(): String{
        val request = getCurrentRequest()
        return requireNotBlank(getRequestSessionId(request)){
            "非法访问"
        }
    }


    /**
     * 获取当前请求ip地址
     */
    fun getCurrentIpAddr(): String{
        val request = getCurrentRequest()
        var ip =  request.getHeader("x-forwarded-for").checkValidIp()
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


    private val log = LoggerFactory.getLogger("misc")

    /**
     * 生成session id cookie
     */
    internal fun generateSessionIdIfNotExist(request: HttpServletRequest, response: HttpServletResponse): String {
        // 判断session id cookie是否存在
        var sessionId = getRequestSessionId(request)
        if(sessionId.isNullOrBlank()){
            sessionId = globalId()
            val cookie = Cookie(DB_SYNC_SESSION_KEY, sessionId).also {
                it.maxAge = Duration.ofDays(300).seconds.toInt()
                it.path = "/"
            }
            log.info("create session id [${sessionId}]: ${getCurrentRequest().requestURI}")
            response.addCookie(cookie)
            request.setAttribute(DB_SYNC_SESSION_KEY, sessionId)
        }
        return sessionId
    }
}




private fun String?.checkValidIp() : String?{
    if(!this.isNullOrBlank() && "unknown" != this.lowercase()){
        return this
    }
    return null
}