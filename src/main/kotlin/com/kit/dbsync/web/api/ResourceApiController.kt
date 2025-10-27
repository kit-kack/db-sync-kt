// Created by kitkack on 2025/10/25.
package com.kit.dbsync.web.api

import com.kit.dbsync.web.utils.globalId
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.SingleColumnRowMapper
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.util.concurrent.TimeUnit

@RestController
@RequestMapping("/api/resource")
@CrossOrigin(origins = ["*"])
class ResourceApiController(
    private val jdbcTemplate: NamedParameterJdbcTemplate
) {

    @RequestMapping("/upload")
    fun upload(file: MultipartFile, remark: String): String {
        val id = globalId()
        val insertSql = """
            insert into db_sync_resources(id,res, remark)
            values (:id, :res, :remark)
        """.trimIndent()
        assert(jdbcTemplate.update(insertSql, mapOf(
            "id" to id,
            "res" to file.bytes,
            "remark" to remark
        )) > 0)
        return id
    }

    @GetMapping("/preview/{id}")
    fun preview(@PathVariable id: String): ResponseEntity<ByteArray> {
        val selectSql = """
            select res from db_sync_resources where id = :id
        """.trimIndent()
        val res = jdbcTemplate.queryForObject(selectSql,mapOf(
            "id" to id
        ), SingleColumnRowMapper<ByteArray>()) ?: throw IllegalArgumentException("Resource not found")

        return ResponseEntity
            .ok()
            .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS))
            .body(res)
    }


    /**
     * 每天凌晨0点执行，删除未被使用的资源
     */
    @Scheduled(cron = "0 0 0 * * *")
    fun cleanUnusedResources(){
        val deleteSql = """
            delete from db_sync_resources r where not exists (
                select 1 from db_sync_scene s where s.logo_id = r.id or s.bg_id = r.id
            )
        """.trimIndent()
        jdbcTemplate.update(deleteSql,mapOf<String, Any>())
    }
}