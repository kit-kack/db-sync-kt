// Created by kitkack on 2026/2/3.
package com.kit.dbsync.web.service

import com.fasterxml.jackson.annotation.JsonIgnore
import com.kit.dbsync.core.RunSqlCommand
import com.kit.dbsync.core.config.ConfigFlyweightImpl
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.event.*
import com.kit.dbsync.core.gen.storage.useFileSqlStorage
import com.kit.dbsync.core.model.LiteTable
import com.kit.dbsync.core.query.MetadataQuery
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.utils.parseYamlToMap
import com.kit.dbsync.web.api.DbSyncSceneRequest
import com.kit.dbsync.web.api.DbSyncTestConnectionRequest
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.model.ConfJson
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.support.Constants
import com.kit.dbsync.web.support.DbSyncInitialCommentFn
import com.kit.dbsync.web.support.WebMisc
import com.zaxxer.hikari.util.DriverDataSource
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import org.springframework.stereotype.Service
import org.springframework.util.StringUtils
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

@Service
class DbSyncService(
    private val sceneService: SceneService,
    private val sceneConfService: SceneConfService,
    private val moduleService: ModuleService,
    private val dbSyncInterceptorService: DbSyncInterceptorService,
    private val securityService: SecurityService,
    private val threadPoolExecutor: ThreadPoolTaskExecutor
) : DbEventListener {
    companion object {
        private val log = LoggerFactory.getLogger(DbSyncService::class.java)
    }

    data class RunningSessionInfo(
        val execIpAddr: String,
        val sessionId: String,
        @all:JsonIgnore val dbSyncThread: DbSyncThread,
        val startTime: Long = System.currentTimeMillis()
    )

    /**
     * 运行会话主要执行人map
     */
    internal val mainRunningSessionInfoMap = ConcurrentHashMap<String, RunningSessionInfo>()
    internal val sseEmitterConsumerMap =
        ConcurrentHashMap<String, ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>>>()

    private fun removeSseEmitter(sessionId: String, sceneId: String) {
        // 会话离开事件
        this.noticeSessionJoinOrLeaveEvent(sceneId, false)
        val emitters = sseEmitterConsumerMap[sceneId]
        emitters?.remove(sessionId)
        if (emitters.isNullOrEmpty()) {
            sseEmitterConsumerMap.remove(sceneId)
            mainRunningSessionInfoMap.remove(sceneId)
        }
    }

    /**
     * 新建一个SseEmitter并新增或加入db-sync
     */
    fun newSseEmitter(request: DbSyncSceneRequest): Pair<Boolean, SseEmitter> {
        val sceneId = request.sceneId
        val scene = sceneService.detail(sceneId, false)
        val sceneIdDesc = scene.name
        val sessionId = securityService.getNowUsername()
        val isNew = !mainRunningSessionInfoMap.containsKey(sceneId)
        val sessionInfo = mainRunningSessionInfoMap.computeIfAbsent(sceneId) { _ ->
            // 获取当前请求ip地址
            val execIpAddr = WebMisc.getCurrentIpAddr()
            RunningSessionInfo(
                execIpAddr = execIpAddr, sessionId = sessionId, DbSyncThread(
                    request, scene,
                    execIpAddr, sessionId
                ).also {
                    log.info("start a new DbSyncThread for sceneId: $sceneIdDesc")
                    it.start()
                })
        }
        val sseEmitter = SseEmitter(0L).apply {
            this.onCompletion {
                log.info("SseEmitter is removed onCompletion: $sceneIdDesc")
                removeSseEmitter(sessionId, sceneId)
            }
            this.onError {
                log.error("SseEmitter is removed onError: $sceneIdDesc", it)
                removeSseEmitter(sessionId, sceneId)
            }
            this.onTimeout {
                log.error("SseEmitter is removed onTimeout: $sceneIdDesc")
                removeSseEmitter(sessionId, sceneId)
            }
        }
        sseEmitterConsumerMap.computeIfAbsent(sceneId) { _ ->
            ConcurrentHashMap()
        }.computeIfAbsent(sessionId) { _ ->
            CopyOnWriteArrayList()
        }.add(sseEmitter)

        // 推送任务真实开始时间事件，中途加入会话的客户端也能拿到准确计时起点
        sseEmitter.send(SseEmitter.event().data(StartTimeEvent(sessionInfo.startTime)).id(sceneId))

        // 加入会话
        this.noticeSessionJoinOrLeaveEvent(sceneId, true)


        return isNew to sseEmitter
    }

    /**
     * 通知会话加入或离开事件
     */
    fun noticeSessionJoinOrLeaveEvent(sceneId: String, isJoin: Boolean) {
        val log =
            "用户[${WebMisc.getCurrentIpAddr()}](${securityService.getNowUsername()})" + (if (isJoin) "加入" else "离开") + "会话"

        this.notifyDbEvent(LogEvent(log).also {
            it.profile = sceneId
        })
    }

    override fun onEvent(event: DbEvent) {
        if (event is SqlGenEvent) {
            return
        }
        this.notifyDbEvent(event)
    }

    fun notifyDbEvent(event: DbEvent) {
        val consumers = sseEmitterConsumerMap[event.profile] ?: return
        log.info("sseEmitter send event: {}", event)
        val message = SseEmitter.event().data(event).id(event.profile)
        val isTaskEnd = event is FinishEvent || event is ErrorEvent
        // 任务结束前推送结束时间事件，前端据此得到最终耗时
        val endTimeMessage = if (isTaskEnd) {
            SseEmitter.event().data(EndTimeEvent(System.currentTimeMillis())).id(event.profile)
        } else null
        try {
            consumers.values.forEach { emitters ->
                emitters.forEach {
                    try {
                        if (endTimeMessage != null) {
                            it.send(endTimeMessage)
                        }
                        it.send(message)
                    } catch (e: Exception) {
                        if (e.message?.contains("你的主机中的软件中止了一个已建立的连接。") == true) {
                            log.info("terminate session because of IOException: ${e.message}")
                            it.completeWithError(e)
                        } else {
                            it.send(
                                SseEmitter.event().data(ErrorEvent(e.message ?: "IOException", throwable = e))
                                    .id(event.profile)
                            )
                            log.error("ignore IOException: ${e.message}", e)
                        }
                    }


                    if (event is FinishEvent) {
                        it.complete()
                    } else if (event is ErrorEvent) {
                        it.completeWithError(event.throwable)
                    }
                }
            }
        } catch (e: Exception) {
            log.error("send event error: ${e.message}", e)
        }

        if (isTaskEnd) {
            terminate(event.profile)
        }

    }


    fun terminate(sceneId: String) {
        val sessionInfo = mainRunningSessionInfoMap.remove(sceneId)
        if (sessionInfo != null) {
            log.info("请求终止场景[$sceneId]")
            sseEmitterConsumerMap.remove(sceneId)
            // 这里终止同步线程
            try {
                sessionInfo.dbSyncThread.interrupt()
            } catch (e: Exception) {
                log.error("stop db-sync thread error", e)
            }

            log.info("db-sync scene[$sceneId] is terminated")
        }

    }

    @Suppress("UNCHECKED_CAST")
    fun loadTableList(sceneId: String, env: Env): List<LiteTable> {
        val scene = sceneService.detail(sceneId, false)
        val target = initialDataSourceConfig(scene, env)
        val test = initialDataSourceConfig(scene, Env.TEST)

        val currentDialect = readDataSourcePropertiesNow(target, "dialect", true)!!
        val targetDialect = readDataSourcePropertiesNow(test, "dialect", true)!!


        val datasource = DriverDataSource(
            readDataSourcePropertiesNow(target, "jdbcUrl", true),
            readDataSourcePropertiesNow(target, "driverClassName", true),
            Properties(),
            readDataSourcePropertiesNow(target, "username", true),
            readDataSourcePropertiesNow(target, "password", true),
        )
        val sqlQuery = SqlQuery(NamedParameterJdbcTemplate(datasource))
        val metadataQuery = MetadataQuery(sqlQuery, currentDialect, targetDialect,this.threadPoolExecutor)

        return sqlQuery.useConnection {
            metadataQuery.resolveAllLiteTable(
                it,
                readDataSourcePropertiesNow(target, "schema", false)
            )
        }!!

    }

    fun testConnection(request: DbSyncTestConnectionRequest): Map<String, Any> {
        return try {
            val datasource = DriverDataSource(
                request.jdbcUrl,
                request.driverClassName,
                Properties(),
                request.username,
                request.password ?: "",
            )
            val sqlQuery = SqlQuery(NamedParameterJdbcTemplate(datasource))
            val valid = sqlQuery.useConnection {
                it.isValid(300)
            }!!
            mapOf("success" to valid, "message" to "连接成功")
        } catch (e: Exception) {
            log.error("test connection error", e)
            mapOf("success" to false, "message" to (e.message ?: "连接失败"))
        }
    }

    private fun readDataSourcePropertiesNow(map: Map<String, Any?>, key: String, required: Boolean): String? {
        val result = map[key]?.toString()
        check(!required || StringUtils.hasText(result)) {
            "dataSource配置文件中缺少$key"
        }
        return result
    }

    /**
     * 运行配置
     */
    fun runDbSync(
        scene: Scene,
        tableConf: ConfJson? = null,
        configuration: String? = null,
        command: RunSqlCommand,
    ) {
        val config = if (configuration.isNullOrBlank()) {
            sceneConfService.getMergedConf(scene.id!!, tableConf)
        } else {
            sceneConfService.getFullConf(scene, configuration)
        }
        // 获取META配置
        val metaConfig = moduleService.getModuleItem(
            scene.id!!,
            Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN,
            Constants.Modules.MODULE_GENERAL_SYNC_META_LOOKUP
        )
        val metaMap = metaConfig?.code?.let {
            try {
                parseYamlToMap(it)
            } catch (_: Exception) {
                null
            }
        } ?: mutableMapOf()


        val finalMap = mutableMapOf<String, Any?>()
        finalMap.putAll(config)
        finalMap["meta"] = metaMap


        val eventDispatcher = DefaultDbEventDispatcher()
        eventDispatcher.addListener(EventLogOutputHandler())
        eventDispatcher.addListener(this)
        val configFlyweight = ConfigFlyweightImpl(
            scene.id!!,
            finalMap,
            eventDispatcher,
            executor = this.threadPoolExecutor
        )
        dbSyncInterceptorService.getAllScriptInterceptors().forEach { (name, interceptor) ->
            configFlyweight.registerInterceptor(name,interceptor)
        }
        configFlyweight.execute(command)
    }

    /**
     * 初始化配置
     */
    @Suppress("UNCHECKED_CAST")
    private fun initialDataSourceConfig(scene: Scene, env: Env): Map<String, Any?> {
        val confJson = requireNotNull(sceneConfService.getConfJson(scene.id!!, env.name.lowercase())) {
            "数据库配置为空"
        }
        val result = mutableMapOf<String, Any?>()
        result.putAll(confJson)
        val pwd = if (env == Env.TEST) {
            scene.testPwd
        } else {
            scene.devPwd
        }
        result["password"] = pwd
        return result
    }


    /**
     * 内部运行数据框同步线程
     */
    inner class DbSyncThread(
        private val request: DbSyncSceneRequest,
        private val scene: Scene,
        private val execIpAddr: String,
        private val username: String,
    ) :
        Thread("sync[${scene.name}]") {
        override fun run() {
            try {
                this@DbSyncService.runDbSync(
                    scene,
                    tableConf = request.tableConf,
                    configuration = request.configuration
                ) {
                    it.useFileSqlStorage(
                        DbSyncInitialCommentFn(username, execIpAddr, it.configFlyweight),
                        targetDirname = "${scene.id}/${Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN}"
                    ) {
                        syncStructureAndData {
                            check(!isInterrupted) {
                                "用户中断操作"
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                log.error("db-sync error", e)
                this@DbSyncService.notifyDbEvent(
                    ErrorEvent(
                        content = "执行失败，回滚: ${e.message}",
                        stackTrace = "执行失败，回滚: ${e.stackTraceToString()}", throwable = e
                    ).also {
                        it.profile = request.sceneId
                    })
            }
        }
    }

}

/**
 * 任务开始时间事件（毫秒时间戳）
 */
class StartTimeEvent(val startTime: Long) : DbEvent("start-time") {
    override fun log() = "任务开始时间: ${Date(startTime)}"
}

/**
 * 任务结束时间事件（毫秒时间戳）
 */
class EndTimeEvent(val endTime: Long) : DbEvent("end-time") {
    override fun log() = "任务结束时间: ${Date(endTime)}"
}
