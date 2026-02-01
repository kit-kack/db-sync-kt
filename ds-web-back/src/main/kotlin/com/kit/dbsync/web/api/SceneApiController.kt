package com.kit.dbsync.web.api

import cn.dev33.satoken.stp.StpUtil
import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.dsl.script.ScriptManager
import com.kit.dbsync.web.configuration.AdminVisit
import com.kit.dbsync.web.configuration.GeneralView
import com.kit.dbsync.web.configuration.UserVisit
import com.kit.dbsync.web.model.*
import com.kit.dbsync.web.support.WebMisc
import jakarta.validation.constraints.NotBlank
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.*


@RestController
@RequestMapping("/api/scene")
@CrossOrigin(origins = ["*"])
class SceneApiController(
    private val sceneService: SceneService,
    private val moduleService: ModuleService
) {


    @UserVisit
    @GetMapping("/all")
    fun listAll(): List<Scene>{
        val sceneMapper = sceneService.mapper
        val list = if(UserRole.ADMIN.isCurrentUserScoped()){
            sceneMapper.listAll()
        }else {
            sceneMapper.listAllWithPolicy(StpUtil.getLoginIdAsString())
        }
        return list
    }

    @UserVisit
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
        val uniqueId = WebMisc.genUniqueScriptId(
            sceneId = finalScene.id!!,
        )
        ScriptManager.deleteScriptCachePrefix(uniqueId)
        // 再次查询，用于前端刷新显示
        return finalScene
    }


    @DeleteMapping("/{sceneId}")
    @AdminVisit
    fun deleteScene(@PathVariable sceneId: String){
        return sceneService.deleteScene(sceneId).also {
            // 清除编译缓存
            val uniqueId = WebMisc.genUniqueScriptId(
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


    @AdminVisit
    @GetMapping("/pwd/{sceneId}/{env}")
    fun pwd(@PathVariable sceneId: String, @PathVariable env: Env): String?{
        val scene = checkNotNull(sceneService.getById(sceneId)){
            "场景不存在"
        }
        return if(env == Env.DEV){
            scene.devPwd
        }else{
            scene.testPwd
        }
    }

    data class ChangeScenePwdVo(
        @field:NotBlank val sceneId: String,
        val env: Env,
        val pwd: String
    )

    @AdminVisit
    @PostMapping("/pwd")
    fun pwd(@RequestBody @Validated changeScenePwdVo: ChangeScenePwdVo){
        val chain = sceneService.updateChain()
            .eq(Scene::id, changeScenePwdVo.sceneId)
        if(changeScenePwdVo.env == Env.DEV){
            chain.set(Scene::devPwd, changeScenePwdVo.pwd)
        }else{
            chain.set(Scene::testPwd, changeScenePwdVo.pwd)
        }

        check(chain.update()){
            "场景不存在"
        }
    }

}
