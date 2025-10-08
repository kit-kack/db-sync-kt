package com.kit.dbsync.web.interceptor

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor
import java.util.*


internal const val DB_SYNC_SESSION_KEY = "dbsessionid"

@Component
class SessionIdCookieInterceptor: HandlerInterceptor {

    companion object {
        private val log = LoggerFactory.getLogger(SessionIdCookieInterceptor::class.java)
    }
    override fun preHandle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any
    ): Boolean {

        // 判断header是否存在
        var sessionId = request.getHeader(DB_SYNC_SESSION_KEY)
        if(sessionId.isNullOrBlank()){
            sessionId = UUID.randomUUID().toString()
            log.info("create a new session id: {}", sessionId)
            response.addHeader(DB_SYNC_SESSION_KEY, sessionId)
            response.addHeader("Access-Control-Expose-Headers", DB_SYNC_SESSION_KEY)
        }
        request.setAttribute(DB_SYNC_SESSION_KEY, sessionId)

        return true
    }
}