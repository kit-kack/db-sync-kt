package com.kit.dbsync.web.api


import cn.dev33.satoken.stp.StpUtil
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
@CrossOrigin(origins = ["*"])
class DbSyncApiController(
    private val sseEventPublisher: SseEventPublisher) {
    companion object {
        private val log = LoggerFactory.getLogger(DbSyncApiController::class.java)
    }



    @PostMapping("/dbsync")
    @UserVisit
    fun runDbSync( @RequestBody request: DbSyncSceneRequest): SseEmitter {
        val (isNew, sseEmitter) = sseEventPublisher.newSseEmitter(request)
        log.info("db sync scene[{}] isNew: {}", request.sceneId, isNew)
        return sseEmitter
    }


    @DeleteMapping("/dbsync")
    @UserVisit
    fun terminate(@RequestParam sceneId: String){
        if(sseEventPublisher.mainRunningSessionInfoMap.containsKey(sceneId)){
            sseEventPublisher.terminate(sceneId)
        }
    }


    @GetMapping("/running")
    @UserVisit
    fun running(@RequestParam scene: String): RunningSessionWrapper? {
        val info = sseEventPublisher.mainRunningSessionInfoMap[scene] ?: return null
        return RunningSessionWrapper(
            info.execIpAddr,
            info.sessionId,
            sseEventPublisher.sseEmitterConsumerMap[scene]?.size ?: 0,
            if(StpUtil.getLoginIdAsString() == info.sessionId) "self" else "other"
        )
    }

    data class RunningSessionWrapper(
        val execIpAddr: String,
        val sessionId: String,
        val sessionCount: Int,
        val type: String
    )
}