package com.kit.dbsync.web.api

import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.dsl.script.ScriptManager
import com.kit.dbsync.web.configuration.AdminVisit
import com.kit.dbsync.web.configuration.GeneralView
import com.kit.dbsync.web.model.ModuleService
import com.kit.dbsync.web.model.ModuleTemplate
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.model.SceneService
import com.kit.dbsync.web.support.AdminSessionHolder
import com.kit.dbsync.web.support.WebMisc
import com.kit.dbsync.web.support.genUniqueId
import org.springframework.web.bind.annotation.*


@RestController
@RequestMapping("/api/scene")
@CrossOrigin(origins = ["*"])
class RemoteSceneApiController(
    private val adminSessionHolder: AdminSessionHolder,
    private val sceneService: SceneService,
    private val moduleService: ModuleService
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

        // 清除编译缓存
        val uniqueId = ScriptManager.genUniqueId(
            sceneId = finalScene.id!!,
        )
        ScriptManager.deleteScriptCachePrefix(uniqueId)
        // 再次查询，用于前端刷新显示
        return this.detail(finalScene.id!!)
    }


    @DeleteMapping("/{sceneId}")
    @AdminVisit
    fun deleteScene(@PathVariable sceneId: String){
        return sceneService.deleteScene(sceneId).also {
            // 清除编译缓存
            val uniqueId = ScriptManager.genUniqueId(
                sceneId = sceneId,
            )
            ScriptManager.deleteScriptCachePrefix(uniqueId)
        }
    }



    @JsonView(GeneralView::class)
    class SceneFormInfo{
        var groupList: List<String>? = null
        var templateList: List<ModuleTemplate>? = null
    }

    /**
     * 场景详情界面所需信息数据
     */
    @GetMapping("/info")
    @AdminVisit
    @JsonView(GeneralView::class)
    fun info(): SceneFormInfo{
        val result = SceneFormInfo()
        result.groupList = sceneService.mapper.listAllValidGroupNameList()
        result.templateList = moduleService.listAllRootTemplate()
        return result
    }
}
