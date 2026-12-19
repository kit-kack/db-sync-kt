package com.kit.dbsync.core.config.interceptor

open class InterceptorUsage(
    val interceptorName: String,
    val attrs: Map<String, Any?> = emptyMap()
)

class ValidInterceptorUsage(
    val interceptor: Interceptor,
    val attrs: Map<String, Any?> = emptyMap(),
    val interceptorName: String = ""
)