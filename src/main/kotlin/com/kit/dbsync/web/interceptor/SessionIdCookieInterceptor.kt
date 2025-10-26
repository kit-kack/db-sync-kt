package com.kit.dbsync.web.interceptor

import com.kit.dbsync.web.store.GlobalStore
import com.kit.dbsync.web.utils.getRequestSessionId
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor
import java.util.*


internal const val DB_SYNC_SESSION_KEY = "dbsessionid"
internal const val DB_SYNC_VISIT_KEY = "db-sync-visit"
@Component
class SessionIdCookieInterceptor(
    private val globalStore: GlobalStore
): HandlerInterceptor {

    override fun preHandle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any
    ): Boolean {
        response.addHeader("Access-Control-Expose-Headers", DB_SYNC_VISIT_KEY)
        if(getRequestSessionId(request).isNullOrBlank()){
            response.sendError(403,"非法访问")
            response.addHeader(DB_SYNC_VISIT_KEY,"invalid")
            return false
        }

        if(globalStore.isAdminVisit()){
            response.addHeader(DB_SYNC_VISIT_KEY,"admin")
        }else{
            response.addHeader(DB_SYNC_VISIT_KEY,"visitor")
        }

        return true
    }
}