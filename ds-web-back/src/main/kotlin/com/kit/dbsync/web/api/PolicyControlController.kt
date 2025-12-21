// Created by kitkack on 2025/10/26.
package com.kit.dbsync.web.api

import com.kit.dbsync.core.utils.asTrue
import com.kit.dbsync.web.model.VisitMapper
import com.kit.dbsync.web.support.AdminSessionHolder
import com.kit.dbsync.web.support.WebMisc
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import java.nio.charset.StandardCharsets
import java.util.*

private const val IGNORE_DIRECT_HEADER = "ds-ignore-redirect"

@Controller
@RequestMapping("/")
class PolicyControlController(
    private val adminSessionHolder: AdminSessionHolder,
    private val visitMapper: VisitMapper,
    @param:Value($$"${db-sync.username}") private val username: String,
    @param:Value($$"${db-sync.password}") private val password: String,
) {

    @RequestMapping($$"${db-sync.admin-url}")
    fun admin(request: HttpServletRequest, response: HttpServletResponse) {
        // 获取请求头
        val authorization = request.getHeader("Authorization")
        if(authorization != null){

            // 验证用户名和密码
            val credentials = authorization.substring("Basic ".length)
            // base64解码
            val (username, password) = String(Base64.getDecoder().decode(credentials), StandardCharsets.UTF_8).split(":", limit = 2)
            val isValid = username == this.username && password == this.password
            if(isValid){
                val sessionId = WebMisc.generateSessionIdIfNotExist(request,response)
                adminSessionHolder.isAdminSessionMap.put(sessionId,"admin")


                if(!isIgnoreDirect(request)){
                    // 跳转到db-sync页面
                    response.sendRedirect("/db-sync")
                }


                return
            }
        }
        // 这里为未认证或认证失败场景
        // 触发Basic认证
        val responseHeaders = HttpHeaders()
        responseHeaders.add("WWW-Authenticate", "Basic realm=\"db-sync\"")
        response.addHeader("WWW-Authenticate", "Basic realm=\"db-sync\"")
        response.status = HttpStatus.UNAUTHORIZED.value()

    }

    @RequestMapping("/invite/{sceneId}")
    fun invite(@PathVariable sceneId: String,request: HttpServletRequest,response: HttpServletResponse){
        val sessionId = WebMisc.generateSessionIdIfNotExist(request,response)
        visitMapper.replaceInto(sessionId,sceneId)
        if(!isIgnoreDirect(request)){
            response.sendRedirect("/db-sync")
        }
    }

    /**
     * 根据请求头判断是否忽略跳转
     */
    private fun isIgnoreDirect(request: HttpServletRequest): Boolean {
        return request.getHeader(IGNORE_DIRECT_HEADER).asTrue()
    }


    @RequestMapping("/db-sync")
    fun dbSync(request: HttpServletRequest,response: HttpServletResponse){
        WebMisc.generateSessionIdIfNotExist(request, response)
        if(!isIgnoreDirect(request)){
            // 跳转到index.html页面
            response.sendRedirect("/index.html")
        }
    }
}