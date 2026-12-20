package com.kit.dbsync.web.ai.interceptor

import com.kit.dbsync.web.auth.UserVisit
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 拦截器配置：AI 分析脚本并生成功能介绍
 */
@RestController
@RequestMapping("/api/ai")
class InterceptorAiController(
    private val interceptorAiService: InterceptorAiService,
) {

    @PostMapping("/interceptor-intro")
    @UserVisit
    fun analyzeInterceptorIntro(
        @RequestBody request: InterceptorAiIntroRequest,
    ): InterceptorAiIntroResult {
        return InterceptorAiIntroResult(interceptorAiService.analyzeIntro(request))
    }
}
