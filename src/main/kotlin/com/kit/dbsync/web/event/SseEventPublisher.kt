package com.kit.dbsync.web.event

import com.fasterxml.jackson.annotation.JsonIgnore
import com.kit.dbsync.core.DbKits
import com.kit.dbsync.core.event.DbEvent
import com.kit.dbsync.core.event.FinishEvent
import com.kit.dbsync.core.sync.syncStructureAndData
import com.kit.dbsync.web.interceptor.DB_SYNC_SESSION_KEY
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.context.support.GenericApplicationContext
import org.springframework.stereotype.Service
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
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
    internal val sseEmitterConsumerMap = ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>>()

    private fun removeSseEmitter(sseEmitter: SseEmitter,profile: String){
        val emitters = sseEmitterConsumerMap.get(profile)
        emitters?.remove(sseEmitter)
        if(emitters.isNullOrEmpty()){
            mainRunningSessionInfoMap.remove(profile)
        }
    }

    /**
     * 新建一个SseEmitter并新增或加入db-sync
     */
    fun newSseEmitter(profile: String,configuration: String): Pair<Boolean,SseEmitter> {
        val isNew = !mainRunningSessionInfoMap.containsKey(profile)
        mainRunningSessionInfoMap.computeIfAbsent(profile){ key ->
            val request = (RequestContextHolder.currentRequestAttributes() as ServletRequestAttributes).request
            // 获取当前请求ip地址
            val execIpAddr = getCurrentIpAddr(request)
            RunningSessionInfo(execIpAddr = execIpAddr, sessionId = request.getHeader(DB_SYNC_SESSION_KEY), DbSyncThread(profile, configuration).also {
                log.info("start a new DbSyncThread for profile: $profile")
                it.start()
            })
        }
        val sseEmitter = SseEmitter( 0L)
        sseEmitter.onCompletion {
            log.info("SseEmitter is removed onCompletion: $profile")
            removeSseEmitter(sseEmitter, profile)
        }
        sseEmitter.onError {
            log.error("SseEmitter is removed onError: $profile", it)
            removeSseEmitter(sseEmitter, profile)
        }
        sseEmitter.onTimeout {
            log.error("SseEmitter is removed onTimeout: $profile")
            removeSseEmitter(sseEmitter, profile)
        }

        sseEmitterConsumerMap.computeIfAbsent(profile){ key ->
            CopyOnWriteArrayList()
        }.add(sseEmitter)


        log.info("sseEmitter send RunningEvent")
        sseEmitter.send(SseEmitter.event().data(RunningEvent.INSTANCE).id(profile))

        return isNew to sseEmitter
    }



    @EventListener
    fun notifyDbEvent(event: DbEvent){
        val consumers = sseEmitterConsumerMap[event.profile] ?: return
        log.info("sseEmitter send event: {}", event)
        val message = SseEmitter.event().data(event).id(event.profile)
        consumers.forEach {
            it.send(message)

            if(event is FinishEvent){
                it.complete()
            }
        }
    }


    private fun getCurrentIpAddr(request: HttpServletRequest): String{

        var ip = request.getHeader("x-forwarded-for");

        if (ip == null || ip.isEmpty() || "unknown" == ip.lowercase()) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown" == ip.lowercase()) {
            ip = request.getHeader("http_client_ip");
        }
        if (ip == null || ip.isEmpty() || "unknown" == ip.lowercase()) {
            ip = request.getRemoteAddr();
        }
        if (ip == null || ip.isEmpty() || "unknown" == ip.lowercase()) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown" == ip.lowercase()) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown" == ip.lowercase()) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip != null && ip.indexOf(",") != -1) {
            ip = ip.substring(ip.lastIndexOf(",") + 1, ip.length).trim();
        }
        return ip ?: "unknown";
    }


    inner class DbSyncThread(private val profile: String,
        private val configuration: String) : Thread("db-sync-thread[$profile]"){

        override fun run() {
            try{
                DbKits.execute(profile,configuration,this@SseEventPublisher.applicationContext){
                    it.syncStructureAndData()
                }
            }catch (e: Exception){
                log.error("db-sync error",e)
                val emitters = this@SseEventPublisher.sseEmitterConsumerMap.get(profile)
                emitters?.forEach {
                    it.completeWithError(e)
                }
            }
        }
    }


    fun terminate(profile: String){
        if(mainRunningSessionInfoMap.containsKey(profile)){
            // 这里强制终止线程
            mainRunningSessionInfoMap[profile]?.dbSyncThread?.stop()
            mainRunningSessionInfoMap.remove(profile)
            sseEmitterConsumerMap.remove(profile)
            log.info("db-sync scene[$profile] is terminated")
        }

    }
}