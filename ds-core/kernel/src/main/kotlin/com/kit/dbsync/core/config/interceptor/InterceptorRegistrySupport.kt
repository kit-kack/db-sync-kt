package com.kit.dbsync.core.config.interceptor

import java.util.concurrent.ConcurrentHashMap

abstract class InterceptorRegistrySupport {
    val interceptorMap = ConcurrentHashMap<String, Interceptor>()

    fun registerInterceptor(interceptorName: String, interceptor: Interceptor) {
        interceptorMap[interceptorName.lowercase()] = interceptor
    }

    fun getInterceptor(interceptorName: String): Interceptor? {
        return interceptorMap[interceptorName.lowercase()]
    }
}