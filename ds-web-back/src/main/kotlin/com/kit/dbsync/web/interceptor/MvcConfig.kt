package com.kit.dbsync.web.interceptor

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class MvcConfig(
    private val sessionIdCookieInterceptor: SessionIdCookieInterceptor,
    @param:Value($$"${db-sync.admin-url}") private val adminUrl: String
) : WebMvcConfigurer {
    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(sessionIdCookieInterceptor).addPathPatterns("/**")
            .excludePathPatterns("/db-sync","/api/policy",adminUrl)
    }
}