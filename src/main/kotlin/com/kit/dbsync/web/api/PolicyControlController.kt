// Created by kitkack on 2025/10/26.
package com.kit.dbsync.web.api

import com.kit.dbsync.web.store.GlobalStore
import com.kit.dbsync.web.utils.WebMisc
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseBody

@Controller
@RequestMapping("/")
class PolicyControlController(
    private val jdbcTemplate: NamedParameterJdbcTemplate,
    private val globalStore: GlobalStore
) {

    @RequestMapping($$"${db-sync.admin-url}")
    fun admin(request: HttpServletRequest, response: HttpServletResponse): String {
        val sessionId = WebMisc.generateSessionIdIfNotExist(request,response)
        globalStore.isAdminSessionMap.put(sessionId,"admin")
        return "redirect:/db-sync"
    }

    @RequestMapping("/invite/{sceneId}")
    fun invite(@PathVariable sceneId: String,request: HttpServletRequest,response: HttpServletResponse): String{
        val sessionId = WebMisc.generateSessionIdIfNotExist(request,response)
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
        WebMisc.generateSessionIdIfNotExist(request, response)
        return "forward:/index.html"
    }





    @RequestMapping("/api/policy")
    @Profile("dev")
    @ResponseBody
    @CrossOrigin(origins = ["*"])
    fun devPolicy(sceneId: String?,request: HttpServletRequest,response: HttpServletResponse): String {
        val sessionId = WebMisc.generateSessionIdIfNotExist(request,response)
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