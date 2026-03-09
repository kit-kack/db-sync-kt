package com.kit.dbsync.web.api


import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.rule.RuntimeTableRule
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.web.configuration.UserVisit
import com.kit.dbsync.web.service.DbSyncService
import com.kit.dbsync.web.service.SceneService
import org.slf4j.LoggerFactory
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

/**
 * 场景配置请求
 */
data class DbSyncSceneRequest(
    val sceneId: String,
    val configuration: String,
    val runtimeTableRuleList: List<RuntimeTableRule>?
)

data class DbSyncLoadTableRequest(val sceneId: String, val configuration: String, val env: Env)

@RestController
@RequestMapping("/api/dbsync")
class DbSyncApiController(
    private val dbSyncService: DbSyncService,
    private val sceneService: SceneService
) {
    companion object {
        private val log = LoggerFactory.getLogger(DbSyncApiController::class.java)
    }


    /**
     * 执行 数据库同步 操作
     */
    @PostMapping
    @UserVisit
    fun runDbSync(@RequestBody request: DbSyncSceneRequest): SseEmitter {
        val (isNew, sseEmitter) = dbSyncService.newSseEmitter(request)
        log.info("db sync scene[{}] isNew: {}", request.sceneId, isNew)
        return sseEmitter
    }


    /**
     * 终止 数据库同步 操作
     */
    @DeleteMapping
    @UserVisit
    fun terminate(@RequestParam sceneId: String) {
        sceneService.checkSceneOperate(sceneId)
        dbSyncService.terminate(sceneId)
    }


    /**
     * 加载表格数据，用于可视化编辑
     */
    @PostMapping("/load-table")
    @UserVisit
    fun loadTableList(@RequestBody request: DbSyncLoadTableRequest): List<Table> {
        return dbSyncService.loadTableList(request.sceneId, request.configuration, request.env)
    }
}