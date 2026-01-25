@file:Suppress("UastIncorrectHttpHeaderInspection")

package com.kit.dbsync.web.configuration

import com.kit.dbsync.web.support.AdminSessionHolder
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor


internal const val DB_SYNC_SESSION_KEY = "dbsessionid"
internal const val DB_SYNC_VISIT_KEY = "db-sync-visit"
@Component
class SessionIdCookieInterceptor(
    private val adminSessionHolder: AdminSessionHolder
): HandlerInterceptor {

    override fun preHandle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any
    ): Boolean {
//        response.addHeader("Access-Control-Expose-Headers", DB_SYNC_VISIT_KEY)
//        if(WebMisc.getRequestSessionId(request).isNullOrBlank()){
//            response.sendError(403,"非法访问")
//            response.addHeader(DB_SYNC_VISIT_KEY,"invalid")
//            return false
//        }
//
//        if(adminSessionHolder.isAdminVisit()){
//            response.addHeader(DB_SYNC_VISIT_KEY,"admin")
//        }else{
//            response.addHeader(DB_SYNC_VISIT_KEY,"visitor")
//        }
        response.addHeader(DB_SYNC_VISIT_KEY,"admin")

        return true
    }
}