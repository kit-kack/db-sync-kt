// Created by kitkack on 2025/11/30.
package com.kit.dbsync.web.api


import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.gen.storage.useMemorySqlStorage
import com.kit.dbsync.core.result.StatementType
import com.kit.dbsync.ext.script.ScriptCacheScope
import com.kit.dbsync.ext.script.executeKotlinScript
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserVisit
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.service.DbSyncService
import com.kit.dbsync.web.service.ModuleService
import com.kit.dbsync.web.service.SceneService
import com.kit.dbsync.web.support.DbSyncInitialCommentFn
import com.kit.dbsync.web.support.WebMisc
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/script")
class ScriptApiController(
    private val moduleService: ModuleService,
    private val sceneService: SceneService,
    private val dbSyncService: DbSyncService,
    private val securityService: SecurityService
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
        } catch (_: Exception) {
            Env.DEV
        }
        val result = mutableListOf<Map<String, Any?>>()
        dbSyncService.runDbSync(scene) {
            result.addAll(it.querySql(env, code))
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
        dbSyncService.runDbSync(scene) {
            val fn = DbSyncInitialCommentFn(
                securityService.getNowUsername(),
                WebMisc.getCurrentIpAddr(),
                it.configFlyweight
            )

            result = it.useMemorySqlStorage(fn) {
                executeKotlinScript(
                    code, context.attrs, uniqueId = WebMisc.genUniqueScriptId(
                        sceneId = context.sceneId,
                        domain = context.domain,
                        lookup = context.lookup
                    ),
                    scope = ScriptCacheScope.GLOBAL
                )
            }.getMergedContent(statementType = StatementType.DDL)
        }
        return result
    }


    private fun getSceneAndModuleCode(context: ExecuteContext): Pair<Scene, String> {
        val scene = sceneService.detail(context.sceneId, false)
        val module = checkNotNull(moduleService.getModuleItem(context.sceneId, context.domain, context.lookup)) {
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
