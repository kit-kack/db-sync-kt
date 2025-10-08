package com.kit.dbsync.web.api

import com.kit.dbsync.web.event.SseEventPublisher
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile

@RestController
@RequestMapping("/api/scene")
@CrossOrigin(origins = ["*"])
class RemoteSceneApiController(
    private val jdbcTemplate: NamedParameterJdbcTemplate,
    private val sseEventPublisher: SseEventPublisher
) {


    @GetMapping("/all")
    fun listAll(): List<Map<String, Any>>{
        val sql = """
            select id, name,configuration,last_execution_time,sort,
            case when logo is null then 0 else 1 end as has_logo
            from db_sync_scene
            order by sort,id
        """.trimIndent()
        val list = jdbcTemplate.queryForList(sql, emptyMap<String, Any>())
        list.forEach {
            // 转小写
            val keys = it.keys.toList()
            keys.forEach { key ->
                it[key.lowercase()] = it[key]
            }
        }

        return list
    }



    @PostMapping
    fun saveScene(@RequestBody scene: Map<String, Any>){
        val updateSql = """
            update db_sync_scene
            set configuration = :configuration
            where name = :name
        """.trimIndent()
        val result = jdbcTemplate.update(updateSql,scene)
        if(result > 0){
            return
        }
        val insertSql = """
            insert into db_sync_scene(name, configuration)
            values (:name, :configuration)
        """.trimIndent()
        jdbcTemplate.update(insertSql,scene)
    }


    @PostMapping("/logo")
    fun uploadLogo(@RequestParam sceneId: String, logo: MultipartFile){
        val sql = """
            update db_sync_scene
            set logo = :logo
            where id = :id
        """.trimIndent()
        jdbcTemplate.update(sql, mapOf("id" to sceneId, "logo" to logo.bytes))
    }
}