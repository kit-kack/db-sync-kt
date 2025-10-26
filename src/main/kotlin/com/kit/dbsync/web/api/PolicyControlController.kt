// Created by kitkack on 2025/10/26.
package com.kit.dbsync.web.api

import com.google.common.cache.CacheBuilder
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.web.interceptor.DB_SYNC_SESSION_KEY
import com.kit.dbsync.web.store.GlobalStore
import com.kit.dbsync.web.utils.getCurrentRequest
import com.kit.dbsync.web.utils.getCurrentSessionId
import com.kit.dbsync.web.utils.getRequestSessionId
import com.kit.dbsync.web.utils.globalId
import jakarta.servlet.http.Cookie
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseBody
import java.time.Duration
import java.util.UUID

@Controller
@RequestMapping("/")
class PolicyControlController(
    private val jdbcTemplate: NamedParameterJdbcTemplate,
    private val globalStore: GlobalStore
) {

    companion object {
        private val log = LoggerFactory.getLogger(PolicyControlController::class.java)
    }








    @RequestMapping("/oh-my-god")
    fun admin(request: HttpServletRequest,response: HttpServletResponse): String {
        val sessionId = generateCookie(request,response)
        globalStore.isAdminSessionMap.put(sessionId,"admin")
        return "redirect:/db-sync"
    }


    @RequestMapping("/invite/{sceneId}")
    fun invite(@PathVariable sceneId: String,request: HttpServletRequest,response: HttpServletResponse): String{
        val sessionId = generateCookie(request,response)
        val sql = """
            replace into db_sync_visit(session_id,scene_id) values (:sessionId,:sceneId)
        """.trimIndent()
        jdbcTemplate.update(sql,mapOf(
            "sessionId" to sessionId,
            "sceneId" to sceneId
        ))
        return "redirect:/db-sync"
    }


    @RequestMapping("/db-sync")
    fun dbSync(request: HttpServletRequest,response: HttpServletResponse): String{
        generateCookie(request, response)
        return "forward:/index.html"
    }


    private fun generateCookie(request: HttpServletRequest,response: HttpServletResponse): String {
        // 判断session id cookie是否存在
        var sessionId = getRequestSessionId(request)
        if(sessionId.isNullOrBlank()){
            sessionId = globalId()
            val cookie = Cookie(DB_SYNC_SESSION_KEY, sessionId).also {
                it.maxAge = Duration.ofDays(300).seconds.toInt()
                it.path = "/"
            }
            log.info("create session id [${sessionId}]: ${getCurrentRequest().requestURI}")
            response.addCookie(cookie)
        }
        return sessionId
    }


    @RequestMapping("/api/policy")
    @Profile("dev")
    @ResponseBody
    @CrossOrigin(origins = ["*"])
    fun devPolicy(sceneId: String?,request: HttpServletRequest,response: HttpServletResponse): String {
        val sessionId = generateCookie(request,response)
        if("admin" == sceneId){
            globalStore.isAdminSessionMap.put(sessionId,"admin")
        }else if(!sceneId.isNullOrBlank()){
            val sql = """
                replace into db_sync_visit(session_id,scene_id) values (:sessionId,:sceneId)
            """.trimIndent()
            jdbcTemplate.update(sql,mapOf(
                "sessionId" to sessionId,
                "sceneId" to sceneId
            ))
        }
        return "ok"
    }
}