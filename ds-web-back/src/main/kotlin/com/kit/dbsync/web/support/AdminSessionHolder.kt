package com.kit.dbsync.web.support

import com.google.common.cache.CacheBuilder
import org.springframework.stereotype.Service
import java.time.Duration

@Service
class AdminSessionHolder {

    val isAdminSessionMap = CacheBuilder.newBuilder()
        .maximumSize(100)
        .expireAfterAccess(Duration.ofDays(7))
        .build<String, String>()


    fun isAdminVisit(): Boolean {
//        val sessionId = WebMisc.getCurrentSessionId()
//        return isAdminSessionMap.getIfPresent(sessionId) == "admin"
        return true
    }


}