package com.kit.dbsync.web.api

import com.kit.dbsync.web.event.SseEventPublisher
import jakarta.servlet.http.HttpServletResponse
import org.springframework.util.StreamUtils
import org.springframework.web.bind.annotation.*
import java.nio.file.Files
import kotlin.io.path.Path

@RequestMapping("/api/file")
@CrossOrigin(origins = ["*"])
@RestController
class GenFileApiController(
    private val sseEventPublisher: SseEventPublisher
) {


    @GetMapping("/all")
    fun listAll(@RequestParam scene: String) : List<Map<String,Any>> {
        val dir = Path(System.getProperty("user.dir"),"sql",scene)
        return dir.toFile().listFiles()?.filter {
            it != null && it.isFile
        }?.sortedByDescending {
                it.lastModified()
        }?.map {
            mapOf<String, Any>(
                "filename" to it.name,
                "time" to it.lastModified(),
                "size" to it.length(),
            )
        } ?: emptyList()
    }

    @GetMapping("/content")
    fun lookupFileContent(@RequestParam scene: String, @RequestParam filename: String): String? {
        val dir = Path(System.getProperty("user.dir"),"sql",scene,filename)
        return Files.readString(dir)
    }


    @GetMapping("/download")
    fun downloadFile(@RequestParam scene: String, @RequestParam filename: String, response: HttpServletResponse) {
        val dir = Path(System.getProperty("user.dir"),"sql",scene,filename)
        StreamUtils.copy(
            Files.newInputStream(dir),
            response.outputStream
        )
    }

    @GetMapping("/download/latest")
    fun downloadLatestFile(@RequestParam scene: String, response: HttpServletResponse) {
        // 先去判断目前是否在运行中
        check(!sseEventPublisher.mainRunningSessionInfoMap.containsKey(scene)){
            "当前[${scene}]场景正在运行中，此刻不能下载最新文件"
        }
        // 寻找最新文件
        val dir = Path(System.getProperty("user.dir"),"sql",scene)
        val latestFile = dir.toFile().listFiles()?.firstOrNull {
            it != null && it.isFile && it.name.contains("latest")
        } ?: throw IllegalArgumentException("[${scene}]场景下没有最新文件")
        response.addHeader("Access-Control-Expose-Headers", "filename")
        response.addHeader("filename",latestFile.name)

        // 下载最新文件
        StreamUtils.copy(
            Files.newInputStream(latestFile.toPath()),
            response.outputStream
        )
    }
}