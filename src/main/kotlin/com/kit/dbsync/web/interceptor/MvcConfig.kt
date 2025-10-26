package com.kit.dbsync.web.interceptor

import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class MvcConfig(
    private val sessionIdCookieInterceptor: SessionIdCookieInterceptor
) : WebMvcConfigurer {
    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(sessionIdCookieInterceptor).addPathPatterns("/**")
            .excludePathPatterns("/db-sync","/api/policy")
    }
}