package com.kit.dbsync.web.sync

import cn.dev33.satoken.stp.StpUtil
import com.fasterxml.jackson.annotation.JsonIgnore
import com.kit.dbsync.core.DbKits
import com.kit.dbsync.core.event.DbEvent
import com.kit.dbsync.core.event.ErrorEvent
import com.kit.dbsync.core.event.FinishEvent
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.gen.storage.useFileSqlStorage
import com.kit.dbsync.core.sync.syncStructureAndData
import com.kit.dbsync.web.api.DbSyncSceneRequest
import com.kit.dbsync.web.support.WebMisc
import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.context.support.GenericApplicationContext
import org.springframework.stereotype.Service
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

@Service
class SseEventPublisher(private val applicationContext: GenericApplicationContext) {
    companion object {
        private val log = LoggerFactory.getLogger(SseEventPublisher::class.java)
    }

    data class RunningSessionInfo(
        val execIpAddr: String,
        val sessionId: String,
        @JsonIgnore val dbSyncThread: DbSyncThread
    )

    /**
     * 运行会话主要执行人map
     */
    internal val mainRunningSessionInfoMap = ConcurrentHashMap<String, RunningSessionInfo>()
    internal val sseEmitterConsumerMap = ConcurrentHashMap<String, ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>>>()

    private fun removeSseEmitter(sessionId: String,profile: String){
        // 会话离开事件
        this.noticeSessionJoinOrLeaveEvent(profile,false)
        val emitters = sseEmitterConsumerMap[profile]
        emitters?.remove(sessionId)
        if(emitters.isNullOrEmpty()){
            sseEmitterConsumerMap.remove(profile)
            mainRunningSessionInfoMap.remove(profile)
        }
    }

    /**
     * 新建一个SseEmitter并新增或加入db-sync
     */
    fun newSseEmitter(request: DbSyncSceneRequest): Pair<Boolean,SseEmitter> {
        val profile = request.sceneId
        val profileDesc = request.sceneName
        val sessionId = StpUtil.getLoginIdAsString()
        val isNew = !mainRunningSessionInfoMap.containsKey(profile)
        mainRunningSessionInfoMap.computeIfAbsent(profile){ _ ->
            // 获取当前请求ip地址
            val execIpAddr = WebMisc.getCurrentIpAddr()
            RunningSessionInfo(execIpAddr = execIpAddr, sessionId = sessionId, DbSyncThread(request).also {
                log.info("start a new DbSyncThread for profile: $profileDesc")
                it.start()
            })
        }
        val sseEmitter = SseEmitter( 0L).apply {
            this.onCompletion {
                log.info("SseEmitter is removed onCompletion: $profileDesc")
                removeSseEmitter(sessionId, profile)
            }
            this.onError {
                log.error("SseEmitter is removed onError: $profileDesc", it)
                removeSseEmitter(sessionId, profile)
            }
            this.onTimeout {
                log.error("SseEmitter is removed onTimeout: $profileDesc")
                removeSseEmitter(sessionId, profile)
            }
        }
        sseEmitterConsumerMap.computeIfAbsent(profile){ _ ->
            ConcurrentHashMap()
        }.computeIfAbsent(sessionId){ _ ->
            CopyOnWriteArrayList()
        }.add(sseEmitter)

        log.info("sseEmitter send RunningEvent")
        sseEmitter.send(SseEmitter.event().data(RunningEvent()).id(profile))

        // 加入会话
        this.noticeSessionJoinOrLeaveEvent(profile,true)


        return isNew to sseEmitter
    }

    /**
     * 通知会话加入或离开事件
     */
    fun noticeSessionJoinOrLeaveEvent(profile: String, isJoin: Boolean){
        val log = "用户[${WebMisc.getCurrentIpAddr()}](${StpUtil.getLoginIdAsString()})" + (if(isJoin) "加入" else "离开") + "会话"

        this.notifyDbEvent(LogEvent(log).also {
            it.profile = profile
        })
    }



    @EventListener
    fun notifyDbEvent(event: DbEvent){
        val consumers = sseEmitterConsumerMap[event.profile] ?: return
        log.info("sseEmitter send event: {}", event)
        val message = SseEmitter.event().data(event).id(event.profile)
        try {
            consumers.values.forEach { emitters ->
                emitters.forEach {
                    try{
                        it.send(message)
                    }catch (e: Exception){
                        if(e.message?.contains("你的主机中的软件中止了一个已建立的连接。") == true){
                            log.info("terminate session because of IOException: ${e.message}")
                            it.completeWithError(e)
                        }
                        else{
                            it.send(SseEmitter.event().data(ErrorEvent(e.message ?: "IOException", throwable = e)).id(event.profile))
                            log.error("ignore IOException: ${e.message}",e)
                        }
                    }


                    if(event is FinishEvent){
                        it.complete()
                    } else if(event is ErrorEvent){
                        it.completeWithError(event.throwable)
                    }
                }
            }
        }catch (e: Exception){
            log.error("send event error: ${e.message}",e)
        }

        if(event is FinishEvent || event is ErrorEvent){
            terminate(event.profile)
        }
        
    }




    inner class DbSyncThread(private val request: DbSyncSceneRequest) : Thread("sync[${request.sceneName}]"){

        override fun run() {
            try{
                DbKits.execute(request.sceneId,request.configuration,this@SseEventPublisher.applicationContext,request.runtimeTableRuleList){
                    it.useFileSqlStorage{
                        syncStructureAndData {
                            check(!isInterrupted){
                                "用户中断操作"
                            }
                        }
                    }
                }
            }catch (e: Exception){
                log.error("db-sync error",e)
                this@SseEventPublisher.notifyDbEvent(ErrorEvent("执行失败，回滚: ${e.message}", throwable = e).also {
                    it.profile = request.sceneId
                })
            }
        }
    }


    fun terminate(profile: String){
        if(mainRunningSessionInfoMap.containsKey(profile)){
            log.info("请求终止场景[$profile]")
            mainRunningSessionInfoMap.remove(profile)
            sseEmitterConsumerMap.remove(profile)
            // 这里强制终止线程
            try{
                val thread = mainRunningSessionInfoMap[profile]?.dbSyncThread
                thread?.interrupt()
            }catch (e: Exception){
                log.error("stop db-sync thread error",e)
            }

            log.info("db-sync scene[$profile] is terminated")
        }

    }
}