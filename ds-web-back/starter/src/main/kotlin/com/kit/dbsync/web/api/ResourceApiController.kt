// Created by kitkack on 2025/10/25.
package com.kit.dbsync.web.api

import com.kit.dbsync.web.auth.AdminVisit
import com.kit.dbsync.web.model.Resource
import com.kit.dbsync.web.model.ResourceMapper
import com.kit.dbsync.web.support.WebMisc
import org.springframework.http.CacheControl
import org.springframework.http.InvalidMediaTypeException
import org.springframework.http.MediaType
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
            this.fileType = resolveFileType(file.bytes, file.contentType)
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
        val bytes = resource.res ?: return ResponseEntity.badRequest().build()

        return ResponseEntity
            .ok()
            .contentType(resolveMediaType(resource, bytes))
            .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS))
            .body(bytes)
    }

    private fun resolveMediaType(resource: Resource, bytes: ByteArray): MediaType {
        val fileType = resource.fileType?.trim()
        if (!fileType.isNullOrEmpty()) {
            try {
                return MediaType.parseMediaType(fileType)
            } catch (_: InvalidMediaTypeException) {
                // 历史数据或异常类型，回退到内容识别
            }
        }
        return detectMediaType(bytes)
    }

    private fun resolveFileType(bytes: ByteArray, declaredContentType: String?): String {
        val detected = detectMediaType(bytes)
        if (detected != MediaType.APPLICATION_OCTET_STREAM) {
            return detected.toString()
        }
        return declaredContentType?.trim()?.takeIf { it.isNotEmpty() } ?: detected.toString()
    }

    private fun detectMediaType(bytes: ByteArray): MediaType {
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        ) {
            return MediaType.IMAGE_PNG
        }
        if (bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()) {
            return MediaType.IMAGE_JPEG
        }
        if (bytes.size >= 6 && String(bytes, 0, 6, Charsets.US_ASCII).startsWith("GIF8")) {
            return MediaType.IMAGE_GIF
        }
        if (bytes.size >= 12 &&
            String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
        ) {
            return MediaType.parseMediaType("image/webp")
        }
        val textHead = String(bytes, 0, minOf(bytes.size, 512), Charsets.UTF_8).trimStart()
        if (textHead.startsWith("<svg", ignoreCase = true) ||
            (textHead.startsWith("<?xml", ignoreCase = true) && textHead.contains("<svg", ignoreCase = true))
        ) {
            return MediaType.parseMediaType("image/svg+xml")
        }
        return MediaType.APPLICATION_OCTET_STREAM
    }


    /**
     * 每天凌晨0点执行，删除未被使用的资源
     */
    @Scheduled(cron = "0 0 0 * * *")
    fun cleanUnusedResources() {
        resourceMapper.cleanUnusedResources()
    }
}
