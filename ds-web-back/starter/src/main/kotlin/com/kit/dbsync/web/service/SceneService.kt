package com.kit.dbsync.web.service

import com.kit.dbsync.core.config.Env
import com.kit.dbsync.web.api.SceneApiController.SceneFormInfo
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserRole
import com.kit.dbsync.web.model.*
import com.kit.dbsync.web.support.Constants
import com.kit.dbsync.web.support.WebMisc
import com.mybatisflex.kotlin.extensions.condition.and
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
    private val sceneConfService: SceneConfService,
    private val sceneVersionService: SceneVersionService,
) {


    /**
     * 根据当前用户查询场景列表
     */
    @Transactional(readOnly = true)
    fun listAllForCurrentUser(): List<Scene> {
        val isAdmin = securityService.hasRoleForCurrentUser(UserRole.ADMIN)
        val sceneList = if (isAdmin) {
            sceneMapper.listAll()
        } else {
            sceneMapper.listAllWithPolicy(
                securityService.getNowUsername(),
                User.canonicalOAuthPlatform(securityService.getNowOAuthPlatform()),
            )
        }
        val editableSceneIdSet = if (isAdmin) emptySet() else this.loadEditableSceneIdSet()
        sceneList.forEach { scene ->
            val sceneId = scene.id
            scene.canEdit = isAdmin || (sceneId != null && sceneId in editableSceneIdSet)
        }
        return sceneList
    }

    /**
     * 当前用户可编辑保存（can_edit 为 true）的场景 id 集合
     */
    private fun loadEditableSceneIdSet(): Set<String> {
        val username = securityService.getNowUsername()
        val oauthPlatform = User.canonicalOAuthPlatform(securityService.getNowOAuthPlatform())
        return inviteMapper.selectListByCondition(
            (Invite::username eq username) and (Invite::oauthPlatform eq oauthPlatform) and
                    (Invite::canEdit eq true)
        ).mapNotNull { it.sceneId }.toSet()
    }

    /**
     * 当前用户是否拥有该场景的编辑保存权限
     *
     * 管理员与超级管理员对全部场景拥有编辑保存权限；其他用户由授权记录上的 can_edit 决定。
     */
    fun canEditScene(sceneId: String): Boolean {
        if (securityService.hasRoleForCurrentUser(UserRole.ADMIN)) {
            return true
        }
        val invite = inviteMapper.selectOneByCondition(
            (Invite::sceneId eq sceneId) and (Invite::username eq securityService.getNowUsername()) and
                    (Invite::oauthPlatform eq User.canonicalOAuthPlatform(securityService.getNowOAuthPlatform()))
        ) ?: return false
        return invite.canEdit == true
    }

    /**
     * 校验是否能编辑保存场景
     */
    fun checkSceneEdit(sceneId: String) {
        check(this.canEditScene(sceneId)) {
            "无编辑保存权限，请联系管理员开通"
        }
    }

    /**
     * 校验是否能操作场景
     */
    fun checkSceneOperate(sceneId: String) {
        if (securityService.hasRoleForCurrentUser(UserRole.ADMIN)) {
            return
        }
        check(
            sceneMapper.countCurrentScene(
                securityService.getNowUsername(),
                User.canonicalOAuthPlatform(securityService.getNowOAuthPlatform()),
                sceneId,
            ) > 0
        ) {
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
        scene.canEdit = this.canEditScene(sceneId)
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
            // 新建场景默认草稿，未显式指定时不对其他用户可见
            policy = initialScene.policy?.takeIf { it.isNotBlank() } ?: "draft"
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
     * 复制场景
     *
     * 复制来源场景的同步配置（configuration 与 main/test/dev 三份配置项）、
     * 数据库密码（test_pwd / dev_pwd）以及模块配置（db_sync_module）。
     * 前端只提交新场景的名称、分组与访问策略。
     */
    private fun copyScene(sourceSceneId: String, initialScene: Scene): Scene {
        val source = checkNotNull(sceneMapper.selectOneById(sourceSceneId)) {
            "源场景不存在"
        }
        val sourceName = source.name?.takeIf { it.isNotBlank() } ?: "场景"
        val scene = Scene().apply {
            id = WebMisc.globalId()
            name = this@SceneService.uniqueCopySceneName(
                initialScene.name?.trim()?.takeIf { it.isNotEmpty() } ?: "${sourceName}（副本）"
            )
            sort = sceneMapper.selectMaxSort() + 1
            // 复制出的场景按新建场景处理，访问权限默认草稿，避免副本意外对其他人可见
            policy = initialScene.policy?.takeIf { it.isNotBlank() } ?: "draft"
            groupName = initialScene.groupName?.takeIf { it.isNotBlank() } ?: source.groupName
            configuration = source.configuration
            testPwd = source.testPwd
            devPwd = source.devPwd
        }
        sceneMapper.insert(scene)
        val newSceneId = checkNotNull(scene.id)
        this.copySceneConf(sourceSceneId, newSceneId)
        this.copySceneModules(sourceSceneId, newSceneId)
        return scene
    }

    /**
     * 复制来源场景的配置项（main/test/dev 三份）
     */
    private fun copySceneConf(sourceSceneId: String, newSceneId: String) {
        val confList = configMapper.selectListByCondition(Config::sceneId eq sourceSceneId)
        if (confList.isEmpty()) {
            return
        }
        configMapper.insertBatch(confList.map { conf ->
            Config().apply {
                item = conf.item
                sceneId = newSceneId
                json = conf.json
            }
        })
    }

    /**
     * 复制来源场景的模块配置（含已禁用模块与自定义模块代码）
     */
    private fun copySceneModules(sourceSceneId: String, newSceneId: String) {
        val moduleList = moduleMapper.listAllOfScene(sourceSceneId)
        if (moduleList.isEmpty()) {
            return
        }
        moduleMapper.insertBatch(moduleList.map { module ->
            Module().apply {
                sceneId = newSceneId
                domain = module.domain
                lookup = module.lookup
                profile = module.profile
                name = module.name
                desc = module.desc
                language = module.language
                code = module.code
                disabled = module.disabled
            }
        })
    }

    /**
     * 生成不重复的复制场景名称（场景名称在库中唯一）
     */
    private fun uniqueCopySceneName(name: String): String {
        val usedNameSet = sceneMapper.listAll().mapNotNull { it.name }.toSet()
        if (name !in usedNameSet) {
            return name
        }
        var index = 2
        while (true) {
            val candidate = "$name（$index）"
            if (candidate !in usedNameSet) {
                return candidate
            }
            index++
        }
    }

    /**
     * 保存场景以及模块
     *
     * 新建场景仍只允许管理员操作；已有场景的保存需要该场景的编辑保存权限。
     */
    @Transactional
    fun saveScene(scene: Scene): Scene {
        val isNewScene = scene.id == null
        val isCopyScene = isNewScene && !scene.copyFromSceneId.isNullOrBlank()
        if (isNewScene) {
            check(securityService.hasRoleForCurrentUser(UserRole.ADMIN)) {
                "无权限创建场景"
            }
        } else {
            this.checkSceneEdit(scene.id!!)
        }
        val finalScene = if (isNewScene) {
            if (isCopyScene) {
                this.copyScene(scene.copyFromSceneId!!, scene)
            } else {
                this.initScene(scene)
            }
        } else {
            val detail = detail(scene.id!!, false)
            sceneMapper.update(scene, true)
            if (!scene.configuration.isNullOrBlank() && detail.configuration != scene.configuration) {
                sceneConfService.resolveConfiguration(scene.configuration!!, scene.id!!)
            }
            scene
        }
        // 代码模式保存只提交配置，此时不会携带 moduleList，不能因此清空场景已有模块；
        // 复制场景时模块配置随源场景一并复制，不再按弹窗里的模块选择重建
        if (!isCopyScene && scene.moduleList.isNotEmpty()) {
            moduleService.saveModuleListOfScene(finalScene.id!!, scene.moduleList)
        }
        // 记录场景配置历史版本（配置未变化时自动跳过）
        val remark = when {
            isCopyScene -> "复制场景初始配置"
            isNewScene -> "初始化配置"
            else -> "保存配置"
        }
        sceneVersionService.recordSnapshot(finalScene.id!!, remark)
        finalScene.canEdit = true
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
        sceneVersionService.deleteAllOfScene(sceneId)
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
        this.checkSceneEdit(sceneId)

        sceneConfService.saveConf(sceneId, item, json)
        val remark = when (item) {
            SceneConf.TEST.key -> "更新测试库配置"
            SceneConf.DEV.key -> "更新开发库配置"
            else -> "工作台保存配置"
        }
        sceneVersionService.recordSnapshot(sceneId, remark)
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

}
