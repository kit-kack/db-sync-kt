package com.kit.dbsync.web.api

import com.kit.dbsync.core.gen.storage.writer.FileWriterSqlStorageConstant
import com.kit.dbsync.web.auth.UserVisit
import com.kit.dbsync.web.service.SceneService
import jakarta.servlet.http.HttpServletResponse
import org.springframework.util.StreamUtils
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.nio.file.Files
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.io.path.Path

@RequestMapping("/api/file")
@RestController
class GenFileApiController(
    private val sceneService: SceneService
) {

    /**
     * 获取 数据库同步 对应目录下的所有文件列表
     */
    @GetMapping("/all")
    @UserVisit
    fun listAll(@RequestParam sceneId: String, @RequestParam domain: String): List<Map<String, Any>> {
        sceneService.checkSceneOperate(sceneId)
        val now = LocalDateTime.now()
        val latestPrefix =
            "${now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}-${FileWriterSqlStorageConstant.LATEST_SUFFIX}"
        val dir = Path(System.getProperty("user.dir"), "sql", sceneId, domain)
        return dir.toFile().listFiles()?.filter {
            it != null && it.isFile
        }?.sortedByDescending {
            it.lastModified()
        }?.map {
            mapOf<String, Any>(
                "filename" to it.name,
                "isLatest" to it.name.startsWith(latestPrefix),
                "time" to it.lastModified(),
                "size" to it.length(),
            )
        } ?: emptyList()
    }

    /**
     * 获取 数据库同步 对应目录下的文件内容
     */
    @GetMapping("/content")
    @UserVisit
    fun lookupFileContent(
        @RequestParam sceneId: String,
        @RequestParam domain: String,
        @RequestParam filename: String
    ): String? {
        sceneService.checkSceneOperate(sceneId)
        val dir = Path(System.getProperty("user.dir"), "sql", sceneId, domain, filename)
        return Files.readString(dir)
    }


    /**
     * 下载 数据库同步 对应目录下的文件
     */
    @GetMapping("/download")
    @UserVisit
    fun downloadFile(
        @RequestParam sceneId: String,
        @RequestParam domain: String,
        @RequestParam filename: String,
        response: HttpServletResponse
    ) {
        sceneService.checkSceneOperate(sceneId)
        val dir = Path(System.getProperty("user.dir"), "sql", sceneId, domain, filename)
        StreamUtils.copy(
            Files.newInputStream(dir),
            response.outputStream
        )
    }
}