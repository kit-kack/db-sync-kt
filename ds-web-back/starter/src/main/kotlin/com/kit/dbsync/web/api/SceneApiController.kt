package com.kit.dbsync.web.api

import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.utils.requireNotBlank
import com.kit.dbsync.ext.script.ScriptManager
import com.kit.dbsync.web.ai.version.SceneVersionAiDiffResult
import com.kit.dbsync.web.ai.version.SceneVersionAiService
import com.kit.dbsync.web.auth.AdminVisit
import com.kit.dbsync.web.auth.GeneralView
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserVisit
import com.kit.dbsync.web.model.ModuleTemplate
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.service.SceneService
import com.kit.dbsync.web.service.SceneTransferService
import com.kit.dbsync.web.service.SceneVisitService
import com.kit.dbsync.web.service.SceneVersionService
import com.kit.dbsync.web.service.SceneVersionVo
import com.kit.dbsync.web.service.UserService
import com.kit.dbsync.web.support.WebMisc
import org.springframework.web.bind.annotation.*


@RestController
@RequestMapping("/api/scene")
@CrossOrigin(origins = ["*"])
class SceneApiController(
    private val sceneService: SceneService,
    private val sceneVersionService: SceneVersionService,
    private val sceneVersionAiService: SceneVersionAiService,
    private val securityService: SecurityService,
    private val userService: UserService,
    private val sceneVisitService: SceneVisitService,
    private val sceneTransferService: SceneTransferService,
) {


    /**
     * 获取当前用户可访问的场景列表
     */
    @UserVisit
    @GetMapping("/all")
    fun listAll(): List<Scene> {
        return sceneService.listAllForCurrentUser()
    }

    /**
     * 获取场景详情
     */
    @UserVisit
    @GetMapping("/detail/{sceneId}")
    @JsonView(GeneralView::class)
    fun detail(@PathVariable sceneId: String): Scene {
        return sceneService.detail(sceneId, true)
    }


    /**
     * 保存场景
     *
     * 新建场景仅管理员可用；已有场景按该场景的编辑保存权限校验（管理员与超级管理员对全部场景放行）。
     */
    @PostMapping
    @UserVisit
    fun saveScene(@RequestBody scene: Scene): Scene {
        val finalScene = sceneService.saveScene(scene)

        // 清除编译缓存
        val uniqueId = WebMisc.genUniqueScriptId(
            sceneId = finalScene.id!!,
        )
        ScriptManager.deleteGlobalScriptCachePrefix(uniqueId)
        // 再次查询，用于前端刷新显示
        return finalScene
    }

    /**
     * 场景分组重排项：name 为 null 表示未分组
     */
    class SceneGroupOrderRequest {
        var name: String? = null
        var sceneIds: List<String>? = null
    }

    /**
     * 场景树重排请求：按分组顺序及组内场景顺序排列
     */
    class SceneReorderRequest {
        var groups: List<SceneGroupOrderRequest>? = null
    }

    /**
     * 重排左侧场景与分组顺序（仅管理员）
     */
    @AdminVisit
    @PostMapping("/reorder")
    fun reorderScenes(@RequestBody request: SceneReorderRequest) {
        sceneService.reorderScenes(
            (request.groups ?: emptyList()).map { group ->
                SceneService.SceneGroupOrder(
                    name = group.name,
                    sceneIds = group.sceneIds ?: emptyList(),
                )
            }
        )
    }


    /**
     * 删除场景
     */
    @DeleteMapping("/{sceneId}")
    @AdminVisit
    fun deleteScene(@PathVariable sceneId: String) {
        sceneService.deleteScene(sceneId)
        // 清除编译缓存
        val uniqueId = WebMisc.genUniqueScriptId(
            sceneId = sceneId,
        )
        ScriptManager.deleteGlobalScriptCachePrefix(uniqueId)
    }

    /**
     * 导出场景配置
     */
    @AdminVisit
    @GetMapping("/{sceneId}/export")
    fun exportScene(@PathVariable sceneId: String): String {
        return sceneTransferService.exportScene(sceneId)
    }

    /**
     * 导入场景配置的请求体
     */
    class SceneImportRequest {
        var yaml: String? = null
    }

    /**
     * 导入场景配置
     */
    @AdminVisit
    @PostMapping("/import")
    fun importScene(@RequestBody request: SceneImportRequest): Scene {
        return sceneTransferService.importScene(
            requireNotBlank(request.yaml) {
                "导入内容为空"
            }
        )
    }

    @JsonView(GeneralView::class)
    class SceneFormInfo {
        var groupList: List<String>? = null
        var templateList: List<ModuleTemplate>? = null
    }

    /**
     * 场景详情界面所需信息数据
     */
    @GetMapping("/info")
    @AdminVisit
    @JsonView(GeneralView::class)
    fun info(): SceneFormInfo {
        return sceneService.info()
    }


    /**
     * 场景在线访问用户
     */
    data class VisitorVo(
        val username: String,
        val realname: String?,
        val avatarUrl: String?,
        val ip: String,
        val current: Boolean
    )


    /**
     * 上报当前用户访问场景模块，并返回当前在线访问用户列表
     */
    @UserVisit
    @PostMapping("/{sceneId}/visit/{module}")
    fun visit(@PathVariable sceneId: String, @PathVariable module: String): List<VisitorVo> {
        val ip = WebMisc.getCurrentIpAddr()
        val username = securityService.getNowUsername()
        val result = sceneVisitService.visit(sceneId, module, ip)

        val resp = result.visitors.map {
            VisitorVo(
                username = it.username,
                realname = it.realname,
                avatarUrl = it.avatarUrl,
                ip = it.ip,
                current = it.username == username && it.ip == ip
            )
        }
        // 如果只有自己当前一人访问，则不显示
        if (resp.size == 1 && resp.first().current) {
            return emptyList()
        }
        return resp
    }

    /**
     * 获取场景数据库密码
     */
    @AdminVisit
    @GetMapping("/pwd/{sceneId}/{env}")
    fun pwd(@PathVariable sceneId: String, @PathVariable env: Env): String? {
        return sceneService.pwd(sceneId, env)
    }

    /**
     * 获取场景配置
     */
    @UserVisit
    @GetMapping("/{sceneId}/conf/{item}")
    fun getConf(@PathVariable sceneId: String, @PathVariable item: String): Map<String, Any?> {
        return sceneService.getConf(sceneId, item)
    }

    /**
     * 修改场景配置
     */
    @UserVisit
    @PostMapping("/{sceneId}/conf/{item}")
    fun saveConf(
        @PathVariable sceneId: String,
        @PathVariable item: String,
        @RequestBody json: Map<String, Any?>
    ) {
        sceneService.saveConf(sceneId, item, json)
    }

    /**
     * 查询场景历史版本列表
     */
    @UserVisit
    @GetMapping("/{sceneId}/version/list")
    fun listVersions(@PathVariable sceneId: String): List<SceneVersionVo> {
        sceneService.checkSceneOperate(sceneId)
        return sceneVersionService.listVersions(sceneId)
    }

    /**
     * 查询场景历史版本详情（含 YAML 配置）
     */
    @UserVisit
    @GetMapping("/{sceneId}/version/{versionNo}")
    fun getVersion(
        @PathVariable sceneId: String,
        @PathVariable versionNo: Int
    ): SceneVersionVo {
        sceneService.checkSceneOperate(sceneId)
        return sceneVersionService.getVersion(sceneId, versionNo)
    }

    /**
     * 删除指定历史版本（当前最新版本不可删除）
     */
    @UserVisit
    @DeleteMapping("/{sceneId}/version/{versionNo}")
    fun deleteVersion(
        @PathVariable sceneId: String,
        @PathVariable versionNo: Int
    ) {
        sceneService.checkSceneOperate(sceneId)
        sceneService.checkSceneEdit(sceneId)
        sceneVersionService.deleteVersion(sceneId, versionNo)
    }

    class SceneVersionAiDiffRequest {
        var fromVersionNo: Int? = null
        var toVersionNo: Int? = null
        var regenerate: Boolean? = null
    }

    /**
     * 使用 AI 分析两个历史版本的配置差异并生成差异说明
     */
    @UserVisit
    @PostMapping("/{sceneId}/version/ai-diff")
    fun aiDiff(
        @PathVariable sceneId: String,
        @RequestBody request: SceneVersionAiDiffRequest
    ): SceneVersionAiDiffResult {
        sceneService.checkSceneOperate(sceneId)
        val fromVersionNo = requireNotNull(request.fromVersionNo) { "缺少对比版本号" }
        val toVersionNo = requireNotNull(request.toVersionNo) { "缺少目标版本号" }
        return sceneVersionAiService.analyze(
            sceneId,
            fromVersionNo,
            toVersionNo,
            request.regenerate == true,
        )
    }
}
