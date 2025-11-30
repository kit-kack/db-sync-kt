// Created by kitkack on 2025/11/30.
package com.kit.dbsync.web.store

import com.kit.dbsync.web.utils.WebMisc
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service

@Service
class ScenePolicyCheckService(
    private val globalStore: GlobalStore,
    private val jdbcTemplate: NamedParameterJdbcTemplate
) {

    fun checkSceneOperate(sceneId: String){
        if(globalStore.isAdminVisit()){
            return
        }
        // 查询是否有权限操作
        val sessionId = WebMisc.getCurrentSessionId()
        val sql = """
                select count(1) as count
                from db_sync_scene s
                where s.id = :sceneId
                  and (
                     s.policy = 'public' 
                        or ( s.policy = 'auth' and exists( select 1 from db_sync_visit v where v.scene_id = s.id and v.session_id = :sessionId) )
                  )
            """.trimIndent()
        val count = jdbcTemplate.queryForObject(sql, mapOf("sessionId" to sessionId, "sceneId" to sceneId), Int::class.java)
        if(count == null || count == 0){
            throw IllegalArgumentException("无权限操作场景")
        }
    }
}