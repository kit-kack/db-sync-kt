// Created by kitkack on 2025/10/25.
package com.kit.dbsync.web.utils


import com.kit.dbsync.core.utils.requireNotBlank
import com.kit.dbsync.web.interceptor.DB_SYNC_SESSION_KEY
import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import java.util.UUID
import kotlin.text.indexOf
import kotlin.text.isEmpty
import kotlin.text.lastIndexOf
import kotlin.text.lowercase
import kotlin.text.substring

/**
 * 获取全局uuid
 */
fun globalId() = UUID.randomUUID().toString().replace("-", "")

/**
 * 获取当前请求
 */
fun getCurrentRequest() = (RequestContextHolder.currentRequestAttributes() as ServletRequestAttributes).request

/**
 * 获取请求session id
 */
fun getRequestSessionId(request: HttpServletRequest): String? {
    if(request.cookies != null){
        val sessionIdCookie = request.cookies.firstOrNull { cookie -> cookie.name == DB_SYNC_SESSION_KEY }
        if(sessionIdCookie != null && !sessionIdCookie.value.isNullOrBlank()){
            return sessionIdCookie.value
        }
    }
    return  null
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
        ip = ip.substring(ip.lastIndexOf(",") + 1, ip.length).trim();
    }
    return ip ?: "unknown";
}


private fun String?.checkValidIp() : String?{
    if(!this.isNullOrBlank() && "unknown" != this.lowercase()){
        return this
    }
    return null
}