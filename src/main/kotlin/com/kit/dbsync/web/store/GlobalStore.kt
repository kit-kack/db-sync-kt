// Created by kitkack on 2025/10/26.
package com.kit.dbsync.web.store

import com.google.common.cache.CacheBuilder
import com.kit.dbsync.web.utils.getCurrentSessionId
import org.springframework.stereotype.Service
import java.time.Duration

@Service
class GlobalStore {

    val isAdminSessionMap = CacheBuilder.newBuilder()
        .maximumSize(100)
        .expireAfterAccess(Duration.ofDays(1))
        .build<String, String>()


    fun isAdminVisit(): Boolean {
        val sessionId = getCurrentSessionId()
        return isAdminSessionMap.getIfPresent(sessionId) == "admin"
    }


}