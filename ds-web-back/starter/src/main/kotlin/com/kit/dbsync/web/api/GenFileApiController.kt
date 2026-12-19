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
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.io.path.Path

@RequestMapping("/api/file")
@RestController
class GenFileApiController(
    private val sceneService: SceneService
) {

    /**
     * 获取 数据库同步 对应目录下的所有文件列表（SQL 文件 + diff 差异报告）
     */
    @GetMapping("/all")
    @UserVisit
    fun listAll(@RequestParam sceneId: String, @RequestParam domain: String): List<Map<String, Any>> {
        sceneService.checkSceneOperate(sceneId)
        val now = LocalDateTime.now()
        val latestPrefix =
            "${now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}-${FileWriterSqlStorageConstant.LATEST_SUFFIX}"
        val baseDir = baseDir(sceneId, domain)
        val files = baseDir.toFile().listFiles()?.filter {
            it != null && it.isFile
        } ?: return emptyList()
        return files.map {
            val kind = if (it.name.endsWith(FileWriterSqlStorageConstant.DIFF_FILE_SUFFIX)) "diff" else "sql"
            mapOf<String, Any>(
                "filename" to it.name,
                "kind" to kind,
                "isLatest" to it.name.startsWith(latestPrefix),
                "time" to it.lastModified(),
                "size" to it.length(),
            )
        }.sortedByDescending {
            it["time"] as Long
        }
    }

    /**
     * 获取 数据库同步 对应文件内容
     * @param kind 文件类型：sql（默认）或 diff（差异报告 JSON）
     */
    @GetMapping("/content")
    @UserVisit
    fun lookupFileContent(
        @RequestParam sceneId: String,
        @RequestParam domain: String,
        @RequestParam filename: String,
        @RequestParam(defaultValue = "sql") kind: String,
    ): String {
        sceneService.checkSceneOperate(sceneId)
        return Files.readString(resolveFile(sceneId, domain, filename, kind))
    }


    /**
     * 下载 数据库同步 对应文件
     */
    @GetMapping("/download")
    @UserVisit
    fun downloadFile(
        @RequestParam sceneId: String,
        @RequestParam domain: String,
        @RequestParam filename: String,
        @RequestParam(defaultValue = "sql") kind: String,
        response: HttpServletResponse
    ) {
        sceneService.checkSceneOperate(sceneId)
        val file = resolveFile(sceneId, domain, filename, kind)
        StreamUtils.copy(
            Files.newInputStream(file),
            response.outputStream
        )
    }

    private fun baseDir(sceneId: String, domain: String): Path {
        requireSafeSegment(sceneId)
        requireSafeSegment(domain)
        return Path(System.getProperty("user.dir"), "sql", sceneId, domain)
    }

    private fun requireSafeSegment(value: String) {
        require(
            value.isNotBlank() &&
                    value == value.trim() &&
                    !value.contains('/') &&
                    !value.contains('\\') &&
                    !value.contains("..") &&
                    value != "."
        ) { "非法路径参数" }
    }

    private fun resolveFile(sceneId: String, domain: String, filename: String, kind: String): Path {
        require(kind == "sql" || kind == "diff") { "不支持的文件类型: $kind" }
        require(
            filename.isNotBlank() &&
                    filename == filename.trim() &&
                    !filename.contains('/') &&
                    !filename.contains('\\') &&
                    !filename.contains("..") &&
                    filename != "."
        ) { "非法文件名" }
        val base = baseDir(sceneId, domain)
        if (kind == "sql") {
            require(filename.endsWith(".sql")) { "非法文件名" }
        } else {
            require(filename.endsWith(FileWriterSqlStorageConstant.DIFF_FILE_SUFFIX)) { "非法文件名" }
        }
        val normalizedDir = base.normalize()
        val file = normalizedDir.resolve(filename).normalize()
        require(file.parent == normalizedDir && Files.isRegularFile(file)) { "文件不存在" }
        return file
    }
}
