package com.kit.dbsync.web.api


import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.model.LiteTable
import com.kit.dbsync.web.auth.AdminVisit
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserVisit
import com.kit.dbsync.web.model.ConfJson
import com.kit.dbsync.web.service.DbSyncService
import com.kit.dbsync.web.service.SceneService
import jakarta.validation.constraints.NotBlank
import org.slf4j.LoggerFactory
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

/**
 * 场景配置请求
 */
data class DbSyncSceneRequest(
    @NotBlank
    val sceneId: String,
    val tableConf: ConfJson?,
    val configuration: String?
)

data class DbSyncLoadTableRequest(val sceneId: String, val env: Env)

data class DbSyncTestConnectionRequest(
    @field:NotBlank val jdbcUrl: String,
    @field:NotBlank val driverClassName: String,
    @field:NotBlank val username: String,
    val password: String?,
    val schema: String?,
    @field:NotBlank val dialect: String
)

@RestController
@RequestMapping("/api/dbsync")
class DbSyncApiController(
    private val dbSyncService: DbSyncService,
    private val sceneService: SceneService,
    private val securityService: SecurityService
) {
    companion object {
        private val log = LoggerFactory.getLogger(DbSyncApiController::class.java)
    }


    /**
     * 执行 数据库同步 操作
     */
    @PostMapping
//    @UserVisit
    fun runDbSync(@RequestBody @Validated request: DbSyncSceneRequest): SseEmitter {
        // 使用注解存在sse鉴权问题，这里手动鉴权
        check(securityService.isLogin()){
            "无权限操作"
        }
        check(!request.tableConf.isNullOrEmpty() || !request.configuration.isNullOrEmpty()) {
            "tableConf or configuration must be not null"
        }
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
    fun loadTableList(@RequestBody request: DbSyncLoadTableRequest): List<LiteTable> {
        return dbSyncService.loadTableList(request.sceneId, request.env)
    }

    /**
     * 测试数据库连接
     */
    @PostMapping("/test-connection")
    @AdminVisit
    fun testConnection(@RequestBody @Validated request: DbSyncTestConnectionRequest): Map<String, Any> {
        return dbSyncService.testConnection(request)
    }
}