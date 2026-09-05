// Created by kitkack on 2025/10/25.
package com.kit.dbsync.web.api

import com.kit.dbsync.web.auth.AdminVisit
import com.kit.dbsync.web.model.Resource
import com.kit.dbsync.web.model.ResourceMapper
import com.kit.dbsync.web.support.WebMisc
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import java.util.concurrent.TimeUnit

@RestController
@RequestMapping("/api/resource")
@CrossOrigin(origins = ["*"])
class ResourceApiController(
    private val resourceMapper: ResourceMapper
) {

    /**
     * 上传资源
     */
    @AdminVisit
    @RequestMapping("/upload")
    fun upload(file: MultipartFile, remark: String): String {
        val id = WebMisc.globalId()
        val resource = Resource().apply {
            this.id = id
            this.res = file.bytes
            this.remark = remark
        }
        check(resourceMapper.insert(resource) > 0)
        return id
    }

    /**
     * 预览资源
     */
    @GetMapping("/preview/{id}")
    fun preview(@PathVariable id: String): ResponseEntity<ByteArray> {
        val resource = resourceMapper.selectOneById(id) ?: return ResponseEntity.badRequest().build()

        return ResponseEntity
            .ok()
            .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS))
            .body(resource.res)
    }


    /**
     * 每天凌晨0点执行，删除未被使用的资源
     */
    @Scheduled(cron = "0 0 0 * * *")
    fun cleanUnusedResources() {
        resourceMapper.cleanUnusedResources()
    }
}