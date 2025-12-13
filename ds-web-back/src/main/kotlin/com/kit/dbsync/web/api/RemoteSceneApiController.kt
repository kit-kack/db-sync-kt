package com.kit.dbsync.web.api

import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.web.configuration.AdminVisit
import com.kit.dbsync.web.configuration.GeneralView
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.model.SceneService
import com.kit.dbsync.web.support.AdminSessionHolder
import com.kit.dbsync.web.support.WebMisc
import org.springframework.web.bind.annotation.*


@RestController
@RequestMapping("/api/scene")
@CrossOrigin(origins = ["*"])
class RemoteSceneApiController(
    private val adminSessionHolder: AdminSessionHolder,
    private val sceneService: SceneService
) {


    @GetMapping("/all")
    fun listAll(): List<Scene>{
        val sceneMapper = sceneService.mapper
        val list = if(adminSessionHolder.isAdminVisit()){
            sceneMapper.listAll()
        }else {
            sceneMapper.listAllWithPolicy(WebMisc.getCurrentSessionId())
        }
        return list
    }

    @GetMapping("/detail/{sceneId}")
    @JsonView(GeneralView::class)
    fun detail(@PathVariable sceneId: String): Scene{
        return sceneService.detail(sceneId)
    }


    @PostMapping
    @AdminVisit
    fun saveScene(@RequestBody scene: Scene): Scene{
        val finalScene = sceneService.saveScene(scene)
        // 再次查询，用于前端刷新显示
        return this.detail(finalScene.id!!)
    }


    @DeleteMapping("/{sceneId}")
    @AdminVisit
    fun deleteScene(@PathVariable sceneId: String){
        return sceneService.deleteScene(sceneId)
    }
}
