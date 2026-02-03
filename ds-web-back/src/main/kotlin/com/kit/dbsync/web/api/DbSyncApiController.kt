package com.kit.dbsync.web.api


import com.kit.dbsync.core.config.rule.RuntimeTableRule
import com.kit.dbsync.web.configuration.UserVisit
import com.kit.dbsync.web.sync.SseEventPublisher
import org.slf4j.LoggerFactory
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

/**
 * 场景配置请求
 */
data class DbSyncSceneRequest(val sceneId: String,val sceneName: String, val configuration: String, val runtimeTableRuleList: List<RuntimeTableRule>?)


@RestController
@RequestMapping("/api")
class DbSyncApiController(
    private val sseEventPublisher: SseEventPublisher) {
    companion object {
        private val log = LoggerFactory.getLogger(DbSyncApiController::class.java)
    }


    /**
     * 执行 数据库同步 操作
     */
    @PostMapping("/dbsync")
    @UserVisit
    fun runDbSync( @RequestBody request: DbSyncSceneRequest): SseEmitter {
        val (isNew, sseEmitter) = sseEventPublisher.newSseEmitter(request)
        log.info("db sync scene[{}] isNew: {}", request.sceneId, isNew)
        return sseEmitter
    }


    /**
     * 终止 数据库同步 操作
     */
    @DeleteMapping("/dbsync")
    @UserVisit
    fun terminate(@RequestParam sceneId: String){
        if(sseEventPublisher.mainRunningSessionInfoMap.containsKey(sceneId)){
            sseEventPublisher.terminate(sceneId)
        }
    }
}