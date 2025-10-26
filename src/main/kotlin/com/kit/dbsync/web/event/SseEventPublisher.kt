package com.kit.dbsync.web.event

import com.fasterxml.jackson.annotation.JsonIgnore
import com.kit.dbsync.core.DbKits
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.event.DbEvent
import com.kit.dbsync.core.event.ErrorEvent
import com.kit.dbsync.core.event.FinishEvent
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.sync.runningProfileSet
import com.kit.dbsync.core.sync.syncStructureAndData
import com.kit.dbsync.web.interceptor.DB_SYNC_SESSION_KEY
import com.kit.dbsync.web.utils.getCurrentIpAddr
import com.kit.dbsync.web.utils.getCurrentSessionId
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.context.support.GenericApplicationContext
import org.springframework.stereotype.Service
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.io.IOException
import java.util.concurrent.CompletableFuture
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
        val emitters = sseEmitterConsumerMap.get(profile)
        emitters?.remove(sessionId)
        if(emitters.isNullOrEmpty()){
            sseEmitterConsumerMap.remove(profile)
            mainRunningSessionInfoMap.remove(profile)
        }
    }

    /**
     * 新建一个SseEmitter并新增或加入db-sync
     */
    fun newSseEmitter(profile: String,configuration: String): Pair<Boolean,SseEmitter> {
        val sessionId = getCurrentSessionId()
        val isNew = !mainRunningSessionInfoMap.containsKey(profile)
        mainRunningSessionInfoMap.computeIfAbsent(profile){ key ->
            // 获取当前请求ip地址
            val execIpAddr = getCurrentIpAddr()
            RunningSessionInfo(execIpAddr = execIpAddr, sessionId = sessionId, DbSyncThread(key, configuration).also {
                log.info("start a new DbSyncThread for profile: $key")
                it.start()
            })
        }
        val sseEmitter = SseEmitter( 0L).apply {
            this.onCompletion {
                log.info("SseEmitter is removed onCompletion: $profile")
                removeSseEmitter(sessionId, profile)
            }
            this.onError {
                log.error("SseEmitter is removed onError: $profile", it)
                removeSseEmitter(sessionId, profile)
            }
            this.onTimeout {
                log.error("SseEmitter is removed onTimeout: $profile")
                removeSseEmitter(sessionId, profile)
            }
        }
        sseEmitterConsumerMap.computeIfAbsent(profile){ key ->
            ConcurrentHashMap()
        }.computeIfAbsent(sessionId){ key ->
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
        val log = "用户[${getCurrentIpAddr()}](${getCurrentSessionId()})" + (if(isJoin) "加入" else "离开") + "会话"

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




    inner class DbSyncThread(private val profile: String,
        private val configuration: String) : Thread("sync[$profile]"){

        override fun run() {
            try{
                DbKits.execute(profile,configuration,this@SseEventPublisher.applicationContext){
                    it.syncStructureAndData()
                }
            }catch (e: Exception){
                log.error("db-sync error",e)
                this@SseEventPublisher.notifyDbEvent(ErrorEvent("执行失败，回滚: ${e.stackTraceToString()}", throwable = e).also {
                    it.profile = profile
                })
            }
        }
    }


    fun terminate(profile: String){
        if(mainRunningSessionInfoMap.containsKey(profile)){
            log.info("请求终止场景[$profile]")
            runningProfileSet.remove(profile)
            mainRunningSessionInfoMap.remove(profile)
            sseEmitterConsumerMap.remove(profile)
            // 这里强制终止线程
            try{
                mainRunningSessionInfoMap[profile]?.dbSyncThread?.stop()
            }catch (e: Exception){
                log.error("stop db-sync thread error",e)
            }

            log.info("db-sync scene[$profile] is terminated")
        }

    }
}