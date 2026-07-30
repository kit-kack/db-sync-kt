package com.kit.dbsync.web.api

import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.ext.script.ScriptManager
import com.kit.dbsync.web.auth.AdminVisit
import com.kit.dbsync.web.auth.GeneralView
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserVisit
import com.kit.dbsync.web.model.ModuleTemplate
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.service.SceneService
import com.kit.dbsync.web.service.SceneVisitService
import com.kit.dbsync.web.service.UserService
import com.kit.dbsync.web.support.WebMisc
import jakarta.validation.constraints.NotBlank
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.*


@RestController
@RequestMapping("/api/scene")
@CrossOrigin(origins = ["*"])
class SceneApiController(
    private val sceneService: SceneService,
    private val securityService: SecurityService,
    private val userService: UserService,
    private val sceneVisitService: SceneVisitService,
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
     */
    @PostMapping
    @AdminVisit
    fun saveScene(@RequestBody scene: Scene): Scene {
        val finalScene = sceneService.saveScene(scene)

        // 清除编译缓存
        val uniqueId = WebMisc.genUniqueScriptId(
            sceneId = finalScene.id!!,
        )
        ScriptManager.deleteScriptCachePrefix(uniqueId)
        // 再次查询，用于前端刷新显示
        return finalScene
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
        ScriptManager.deleteScriptCachePrefix(uniqueId)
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
        val avatarId: String?,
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
                avatarId = it.avatarId,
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

    data class ChangeScenePwdVo(
        @field:NotBlank val sceneId: String,
        val env: Env,
        val pwd: String
    )

    /**
     * 修改场景数据库密码
     */
    @AdminVisit
    @PostMapping("/pwd")
    fun pwd(@RequestBody @Validated changeScenePwdVo: ChangeScenePwdVo) {
        sceneService.changeEnvPwd(changeScenePwdVo.sceneId, changeScenePwdVo.env, changeScenePwdVo.pwd)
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
    @AdminVisit
    @PostMapping("/{sceneId}/conf/{item}")
    fun saveConf(
        @PathVariable sceneId: String,
        @PathVariable item: String,
        @RequestBody json: Map<String, Any?>
    ) {
        sceneService.saveConf(sceneId, item, json)
    }
}
