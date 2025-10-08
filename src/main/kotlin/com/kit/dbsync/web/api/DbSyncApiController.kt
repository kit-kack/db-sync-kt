package com.kit.dbsync.web.api


import com.kit.dbsync.web.event.SseEventPublisher
import org.slf4j.LoggerFactory
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

/**
 * 场景配置请求
 */
class DbSyncSceneRequest(val name: String, val configuration: String)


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
        val (isNew, sseEmitter) = sseEventPublisher.newSseEmitter(request.name,request.configuration)
        log.info("db sync scene[{}] isNew: {}", request.name, isNew)
        return sseEmitter
    }


    @DeleteMapping("/dbsync")
    fun terminate(@RequestParam scene: String){
        if(sseEventPublisher.mainRunningSessionInfoMap.containsKey(scene)){
            sseEventPublisher.terminate(scene)
        }
    }


    @GetMapping("/running")
    fun running(): Map<String, SseEventPublisher.RunningSessionInfo> {
        return sseEventPublisher.mainRunningSessionInfoMap
    }
}