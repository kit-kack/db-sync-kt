package com.kit.dbsync.web.api

import com.kit.dbsync.web.store.GlobalStore
import com.kit.dbsync.web.utils.WebMisc
import com.kit.kitool.common.StringUtils
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.Resource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.web.bind.annotation.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter


@RestController
@RequestMapping("/api/scene")
@CrossOrigin(origins = ["*"])
class RemoteSceneApiController(
    private val jdbcTemplate: NamedParameterJdbcTemplate,
    private val globalStore: GlobalStore
) {


    @GetMapping("/all")
    fun listAll(): List<Map<String, Any>>{
        val list = if(globalStore.isAdminVisit()){
            val sql = """
                select *
                from db_sync_scene
                order by sort,id
            """.trimIndent()
            jdbcTemplate.queryForList(sql, emptyMap<String, Any>())
        }else {
            val sessionId = WebMisc.getCurrentSessionId()
            val sql = """
                select s.*
                from db_sync_scene s
                where s.policy = 'public' 
                    or ( s.policy = 'auth' and exists( select 1 from db_sync_visit v where v.scene_id = s.id and v.session_id = :sessionId) )
            """.trimIndent()
            jdbcTemplate.queryForList(sql, mapOf(
                "sessionId" to sessionId
            ))
        }
        list.forEach {
            // 转小写
            val keys = it.keys.toList()
            keys.forEach { key ->
                // 转小驼峰
                it[StringUtils.toSmallCamelCase(key)] = it[key]
            }
        }

        return list
    }


    @Value("classpath:template/sync.yml")
    private lateinit var sceneConfigTemplateResource: Resource

    @GetMapping("/init")
    fun initScene(): Map<String, Any> {
        val selectMaxSort = """
            select max(sort) as maxSort
            from db_sync_scene
        """.trimIndent()
        val maxSort = jdbcTemplate.queryForObject(selectMaxSort, emptyMap<String, Any>(), Int::class.java) ?: 0
        val newMaxSort = maxSort+1
        val initConfiguration = sceneConfigTemplateResource.file.readText(Charsets.UTF_8)
        val initScene = mapOf(
            "id" to WebMisc.globalId(),
            "name" to "场景-${LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}-${newMaxSort}",
            "configuration" to initConfiguration,
            "sort" to newMaxSort,
        )
        val insertSql = """
            insert into db_sync_scene(id,name, configuration,sort)
            values (:id,:name, :configuration,:sort)
        """.trimIndent()
        jdbcTemplate.update(insertSql,initScene)
        return initScene
    }


    @PostMapping
    fun saveScene(@RequestBody scene: Map<String, Any>){
        // configuration
        val updateFields = listOf("name","configuration","sort","bgId","logoId","policy")
            .filter {
                scene[it] != null
            }
            .joinToString(", ") {
                "${StringUtils.toUnderlineCase(it)} = :${it}"
            }
        if(updateFields.isEmpty()){
            return
        }
        val updateSql = """
            update db_sync_scene set $updateFields
            where id = :id
        """.trimIndent()
        jdbcTemplate.update(updateSql,scene)
    }


    @DeleteMapping("/{sceneId}")
    fun deleteScene(@PathVariable sceneId: String){
        val params = mapOf("sceneId" to sceneId)
        val deleteSceneSql = """
            delete from db_sync_scene where id = :sceneId
        """.trimIndent()
        jdbcTemplate.update(deleteSceneSql, params)

        val deleteVisitSql = """
            delete from db_sync_visit where scene_id = :sceneId
        """.trimIndent()
        jdbcTemplate.update(deleteVisitSql, params)
    }
}