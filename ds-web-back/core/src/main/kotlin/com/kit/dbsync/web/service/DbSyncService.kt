// Created by kitkack on 2026/2/3.
package com.kit.dbsync.web.service

import com.fasterxml.jackson.annotation.JsonIgnore
import com.kit.dbsync.core.CORE_PACKAGE
import com.kit.dbsync.core.RunSqlCommand
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.readDataSourceProperties
import com.kit.dbsync.core.config.rule.RuntimeRule
import com.kit.dbsync.core.event.DbEvent
import com.kit.dbsync.core.event.ErrorEvent
import com.kit.dbsync.core.event.FinishEvent
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.gen.storage.useFileSqlStorage
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.query.MetadataQuery
import com.kit.dbsync.core.query.QueryFlag
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.utils.parseSyncYml
import com.kit.dbsync.core.utils.requireNotBlank
import com.kit.dbsync.web.api.DbSyncSceneRequest
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.support.Constants
import com.kit.dbsync.web.support.DbSyncInitialCommentFn
import com.kit.dbsync.web.support.WebMisc
import com.zaxxer.hikari.util.DriverDataSource
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.event.EventListener
import org.springframework.context.support.GenericApplicationContext
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.function.Supplier

@Service
class DbSyncService(
    private val sceneService: SceneService,
    private val securityService: SecurityService,
    private val applicationContext: GenericApplicationContext
) {
    companion object {
        private val log = LoggerFactory.getLogger(DbSyncService::class.java)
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
        mainRunningSessionInfoMap.computeIfAbsent(sceneId) { _ ->
            // 获取当前请求ip地址
            val execIpAddr = WebMisc.getCurrentIpAddr()
            RunningSessionInfo(
                execIpAddr = execIpAddr, sessionId = sessionId, DbSyncThread(
                    request, scene,
                    DbSyncInitialCommentFn(sessionId)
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

        log.info("sseEmitter send RunningEvent")
        sseEmitter.send(SseEmitter.event().data(RunningEvent()).id(sceneId))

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


    @EventListener
    fun notifyDbEvent(event: DbEvent) {
        val consumers = sseEmitterConsumerMap[event.profile] ?: return
        log.info("sseEmitter send event: {}", event)
        val message = SseEmitter.event().data(event).id(event.profile)
        try {
            consumers.values.forEach { emitters ->
                emitters.forEach {
                    try {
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

        if (event is FinishEvent || event is ErrorEvent) {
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
    fun loadTableList(sceneId: String, configuration: String, env: Env): List<Table> {
        val scene = sceneService.detail(sceneId, false)
        val config = initialConfig(scene, configuration)
        val datasourceConfig = requireNotNull(config["dataSource"]) as Map<String, Any>
        val base = datasourceConfig["base"] as? Map<String, Any> ?: mapOf()
        val target = datasourceConfig[env.name.lowercase()] as? Map<String, Any> ?: mapOf()
        val test = datasourceConfig[Env.TEST.name.lowercase()] as? Map<String, Any> ?: mapOf()

        val currentDialect = readDataSourceProperties("dialect", true, target, base)!!
        val targetDialect = readDataSourceProperties("dialect", true, test, base)!!


        val datasource = DriverDataSource(
            readDataSourceProperties("jdbcUrl", true, target, base),
            readDataSourceProperties("driverClassName", true, target, base),
            Properties(),
            readDataSourceProperties("username", true, target, base),
            readDataSourceProperties("password", true, target, base),
        )
        val sqlQuery = SqlQuery(NamedParameterJdbcTemplate(datasource))
        val metadataQuery = MetadataQuery(sqlQuery, currentDialect, targetDialect)

        return datasource.connection.use {
            metadataQuery.resolveAllTable(
                it,
                readDataSourceProperties("schema", false, target, base),
                QueryFlag.QUERY_DEFAULT
            )
        }

    }

    /**
     * 运行配置
     */
    fun runDbSync(
        scene: Scene,
        configuration: String,
        isolated: Boolean = false,
        runtimeTableRuleList: List<RuntimeRule>? = null,
        command: RunSqlCommand,
    ) {
        val config = initialConfig(scene, configuration)
        val configFlyweight = ConfigFlyweight(
            scene.id!!,
            config,
            applicationContext,
            runtimeTableRuleList?.iterator()
        )

        val context = if (isolated) {
            AnnotationConfigApplicationContext().also {
                it.environment.setActiveProfiles("core", scene.id!!, scene.name!!)
                // 扫包
                it.scan(CORE_PACKAGE)
            }
        } else {
            applicationContext
        }
        // 进行注册
        context.defaultListableBeanFactory.isAllowBeanDefinitionOverriding = true
        context.registerBean(ConfigFlyweight::class.java, Supplier { configFlyweight })

        if (isolated) {
            // 刷新上下文
            context.refresh()

            configFlyweight.execute(command)

            context.close()
        } else {
            configFlyweight.execute(command)
        }
    }

    /**
     * 初始化配置
     */
    @Suppress("UNCHECKED_CAST")
    private fun initialConfig(scene: Scene, configuration: String): Map<String, Any> {
        val config = parseSyncYml(requireNotBlank(configuration) {
            "场景配置为空,请检查配置"
        })
        overridePwdIfBlank(config, Env.DEV, scene.devPwd)
        overridePwdIfBlank(config, Env.TEST, scene.testPwd)
        return config
    }


    /**
     * 覆盖密码
     */
    @Suppress("UNCHECKED_CAST")
    private fun overridePwdIfBlank(config: Map<String, Any>, env: Env, pwd: String?) {
        if (pwd.isNullOrBlank()) {
            return
        }

        val dataSourceConfig = requireNotNull(config["dataSource"]) as MutableMap<String, Any>
        val base = dataSourceConfig["base"] as? MutableMap<String, Any> ?: mutableMapOf()
        val target = dataSourceConfig[env.name.lowercase()] as? MutableMap<String, Any> ?: mutableMapOf()
        val result = (target["password"] ?: base["password"])?.toString()
        if (result.isNullOrBlank()) {
            target["password"] = pwd
            dataSourceConfig[env.name.lowercase()] = target
        }
    }


    /**
     * 内部运行数据框同步线程
     */
    inner class DbSyncThread(
        private val request: DbSyncSceneRequest,
        private val scene: Scene,
        private val initialCommentFn: DbSyncInitialCommentFn
    ) :
        Thread("sync[${scene.name}]") {
        override fun run() {
            try {
                this@DbSyncService.runDbSync(
                    scene,
                    request.configuration,
                    runtimeTableRuleList = request.runtimeTableRuleList
                ) {
                    it.useFileSqlStorage(
                        initialCommentFn,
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

class RunningEvent : DbEvent("running") {
    override fun log() = "正在运行..."
}