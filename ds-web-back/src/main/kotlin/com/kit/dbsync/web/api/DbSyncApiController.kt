package com.kit.dbsync.web.api


import com.kit.dbsync.core.config.rule.RuntimeTableRule
import com.kit.dbsync.web.support.WebMisc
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
@CrossOrigin(origins = ["*"])
class DbSyncApiController(
    private val sseEventPublisher: SseEventPublisher) {
    companion object {
        private val log = LoggerFactory.getLogger(DbSyncApiController::class.java)
    }



    @PostMapping("/dbsync")
    fun runDbSync( @RequestBody request: DbSyncSceneRequest): SseEmitter {
        val (isNew, sseEmitter) = sseEventPublisher.newSseEmitter(request)
        log.info("db sync scene[{}] isNew: {}", request.sceneId, isNew)
        return sseEmitter
    }


    @DeleteMapping("/dbsync")
    fun terminate(@RequestParam sceneId: String){
        if(sseEventPublisher.mainRunningSessionInfoMap.containsKey(sceneId)){
            sseEventPublisher.terminate(sceneId)
        }
    }


    @GetMapping("/running")
    fun running(@RequestParam scene: String): RunningSessionWrapper? {
        val info = sseEventPublisher.mainRunningSessionInfoMap.get(scene) ?: return null
        val sessionId = WebMisc.getCurrentSessionId()
        return RunningSessionWrapper(
            info.execIpAddr,
            info.sessionId,
            sseEventPublisher.sseEmitterConsumerMap.get(scene)?.size ?: 0,
            if(sessionId == info.sessionId) "self" else "other"
        )
    }

    data class RunningSessionWrapper(
        val execIpAddr: String,
        val sessionId: String,
        val sessionCount: Int,
        val type: String
    )
}