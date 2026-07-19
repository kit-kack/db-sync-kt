package com.kit.dbsync.web.service

import com.kit.dbsync.core.config.Env
import com.kit.dbsync.web.api.SceneApiController.SceneFormInfo
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserRole
import com.kit.dbsync.web.model.*
import com.kit.dbsync.web.support.Constants
import com.kit.dbsync.web.support.WebMisc
import com.mybatisflex.core.update.UpdateChain
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.mapper.query
import com.mybatisflex.kotlin.extensions.wrapper.whereWith
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class SceneService(
    private val securityService: SecurityService,
    private val sceneMapper: SceneMapper,
    private val configMapper: ConfigMapper,
    private val moduleService: ModuleService,
    private val moduleMapper: ModuleMapper,
    private val moduleTemplateMapper: ModuleTemplateMapper,
    private val inviteMapper: InviteMapper,
    private val inviteCodeMapper: InviteCodeMapper,
    private val sceneConfService: SceneConfService
) {


    /**
     * 根据当前用户查询场景列表
     */
    @Transactional(readOnly = true)
    fun listAllForCurrentUser(): List<Scene> {
        return if (securityService.hasRoleForCurrentUser(UserRole.ADMIN)) {
            sceneMapper.listAll()
        } else {
            sceneMapper.listAllWithPolicy(securityService.getNowUsername())
        }
    }

    /**
     * 校验是否能操作场景
     */
    fun checkSceneOperate(sceneId: String) {
        if (securityService.hasRoleForCurrentUser(UserRole.ADMIN)) {
            return
        }
        check(sceneMapper.countCurrentScene(securityService.getNowUsername(), sceneId) > 0) {
            "无权限操作场景"
        }
    }

    /**
     * 查询场景详情
     */
    @Transactional(readOnly = true)
    fun detail(sceneId: String, full: Boolean): Scene {
        this.checkSceneOperate(sceneId)
        val scene = checkNotNull(sceneMapper.selectOneById(sceneId)) {
            "未找到有效场景"
        }
        if (full) {
            scene.moduleList = moduleService.listAllOfScene(sceneId)
        }
        return scene
    }

    /**
     * 查询初始化的配置文件内容
     */
    private fun queryInitConfiguration(profile: String): String {
        val list = moduleTemplateMapper.query {
            select(ModuleTemplate::code)
            whereWith {
                (ModuleTemplate::domain eq Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN)
                    .and(ModuleTemplate::lookup eq Constants.Modules.MODULE_GENERAL_SYNC_YAML_LOOKUP)
                    .and(ModuleTemplate::profile eq profile)
            }
        }
        if (list.isEmpty()) {
            return ""
        }
        return list[0].code ?: ""
    }

    /**
     * 初始化场景
     */
    private fun initScene(initialScene: Scene): Scene {
        val newMaxSort = sceneMapper.selectMaxSort() + 1
        val profile = initialScene.moduleList
            .firstOrNull { it.domain == Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN }
            ?.profile ?: Constants.Modules.DEFAULT_PROFILE
        val initYaml = this.queryInitConfiguration(profile)

        val scene = Scene().apply {
            id = WebMisc.globalId()
            name = initialScene.name
            sort = newMaxSort
            policy = initialScene.policy
            groupName = initialScene.groupName
        }
        sceneMapper.insert(scene)

        if (initYaml.isNotBlank()) {
            try {
                sceneConfService.resolveConfiguration(initYaml, scene.id!!)
            } catch (_: Exception) {
            }
            scene.configuration = initYaml
            sceneMapper.update(scene)
        }

        return scene
    }

    /**
     * 保存场景以及模块
     */
    @Transactional
    fun saveScene(scene: Scene): Scene {
        val finalScene = if (scene.id == null) {
            this.initScene(scene)
        } else {
            val detail = detail(scene.id!!, false)
            sceneMapper.update(scene, true)
            if (!scene.configuration.isNullOrBlank() && detail.configuration != scene.configuration) {
                sceneConfService.resolveConfiguration(scene.configuration!!, scene.id!!)
            }
            scene
        }
        moduleService.saveModuleListOfScene(finalScene.id!!, scene.moduleList)
        return finalScene
    }

    /**
     * 删除场景
     */
    @Transactional
    fun deleteScene(sceneId: String) {
        sceneMapper.deleteById(sceneId)
        inviteMapper.deleteByCondition(Invite::sceneId eq sceneId)
        inviteCodeMapper.deleteByCondition(InviteCode::sceneId eq sceneId)
        moduleMapper.deleteByCondition(Module::sceneId eq sceneId)
        configMapper.deleteByCondition(Config::sceneId eq sceneId)
    }

    /**
     * 场景详情界面所需信息数据
     */
    @Transactional(readOnly = true)
    fun info(): SceneFormInfo {
        val result = SceneFormInfo()
        result.groupList = sceneMapper.listAllValidGroupNameList()
        result.templateList = moduleService.listAllRootTemplate()
        return result
    }

    /**
     * 获取单条 conf
     */
    @Transactional(readOnly = true)
    fun getConf(sceneId: String, item: String): ConfJson {
        this.checkSceneOperate(sceneId)
        return sceneConfService.getConfJson(sceneId, item) ?: emptyMap()
    }

    /**
     * 保存单条 conf，保存后自动合并更新 scene.configuration
     */
    @Transactional
    fun saveConf(sceneId: String, item: String, json: ConfJson) {
        this.checkSceneOperate(sceneId)

        sceneConfService.saveConf(sceneId, item, json)
    }

    /**
     * 查询场景密码
     */
    @Transactional(readOnly = true)
    fun pwd(sceneId: String, env: Env): String? {
        val scene = checkNotNull(sceneMapper.selectOneById(sceneId)) {
            "场景不存在"
        }
        return if (env == Env.DEV) {
            scene.devPwd
        } else {
            scene.testPwd
        }
    }

    /**
     * 修改场景密码
     */
    @Transactional
    fun changeEnvPwd(sceneId: String, env: Env, pwd: String) {
        val chain = UpdateChain.of(sceneMapper)
            .eq(Scene::id, sceneId)
        if (env == Env.DEV) {
            chain.set(Scene::devPwd, pwd)
        } else {
            chain.set(Scene::testPwd, pwd)
        }
        check(chain.update()) {
            "场景不存在"
        }
    }
}
