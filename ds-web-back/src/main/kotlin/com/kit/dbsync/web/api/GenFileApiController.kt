package com.kit.dbsync.web.api

import com.kit.dbsync.web.configuration.UserVisit
import jakarta.servlet.http.HttpServletResponse
import org.springframework.util.StreamUtils
import org.springframework.web.bind.annotation.*
import java.nio.file.Files
import kotlin.io.path.Path

@RequestMapping("/api/file")
@CrossOrigin(origins = ["*"])
@RestController
class GenFileApiController{

    @GetMapping("/all")
    @UserVisit
    fun listAll(@RequestParam sceneId: String) : List<Map<String,Any>> {
        val dir = Path(System.getProperty("user.dir"),"sql",sceneId)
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
    @UserVisit
    fun lookupFileContent(@RequestParam sceneId: String, @RequestParam filename: String): String? {
        val dir = Path(System.getProperty("user.dir"),"sql",sceneId,filename)
        return Files.readString(dir)
    }


    @GetMapping("/download")
    @UserVisit
    fun downloadFile(@RequestParam sceneId: String, @RequestParam filename: String, response: HttpServletResponse) {
        val dir = Path(System.getProperty("user.dir"),"sql",sceneId,filename)
        StreamUtils.copy(
            Files.newInputStream(dir),
            response.outputStream
        )
    }
}