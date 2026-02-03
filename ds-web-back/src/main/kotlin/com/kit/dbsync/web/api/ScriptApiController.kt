// Created by kitkack on 2025/11/30.
package com.kit.dbsync.web.api

import com.kit.dbsync.core.DbKits
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.gen.storage.useMemorySqlStorage
import com.kit.dbsync.dsl.script.runScript
import com.kit.dbsync.web.configuration.UserVisit
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.model.SceneMapper
import com.kit.dbsync.web.service.ModuleService
import com.kit.dbsync.web.support.WebMisc
import kotlinx.coroutines.runBlocking
import org.springframework.context.support.GenericApplicationContext
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/script")
class ScriptApiController(
    private val moduleService: ModuleService,
    private val sceneMapper: SceneMapper,
    private val applicationContext: GenericApplicationContext
) {

    /**
     * 执行 脚本查询
     */
    @PostMapping("/query")
    @UserVisit
    fun query(@RequestBody context: ExecuteContext): List<Map<String, Any?>> {
        val (scene, code) = getSceneAndModuleCode(context)
        val env: Env = try {
             Env.valueOf(context.attrs["env"].toString())
        }catch (_: Exception){
             Env.DEV
        }
        val result = mutableListOf<Map<String,Any?>>()
        DbKits.execute(scene.name!!, scene.configuration!!,applicationContext){
            result.addAll(it.querySql(env,code))
        }
        return result
    }


    /**
     * 执行 脚本代码
     */
    @PostMapping("/execute")
    @UserVisit
    fun execute(@RequestBody context: ExecuteContext): String? {
        val (scene, code) = getSceneAndModuleCode(context)
        var result: String? = null
        DbKits.execute(scene.name!!, scene.configuration!!,applicationContext){
            result = it.useMemorySqlStorage {
                runBlocking {
                    runScript(code,context.attrs, uniqueId = WebMisc.genUniqueScriptId(
                        sceneId = context.sceneId,
                        domain = context.domain,
                        lookup = context.lookup)
                    )
                }
            }.getFinalContent()
        }
        return result
    }


    private fun getSceneAndModuleCode(context: ExecuteContext): Pair<Scene, String> {
        val scene = requireNotNull(sceneMapper.selectOneById(context.sceneId)){
            "未找到有效场景"
        }
        val module = checkNotNull(moduleService.getModuleItem(context.sceneId, context.domain, context.lookup)){
            "未找到有效配置"
        }
        return scene to module.code!!
    }


    class ExecuteContext(
        val sceneId: String,
        val domain: String,
        val lookup: String,
        val attrs: Map<String, Any?> = emptyMap()
    )
}