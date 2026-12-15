package com.kit.dbsync.web.service

import com.kit.dbsync.web.model.*
import com.kit.dbsync.web.support.Constants
import com.mybatisflex.core.update.UpdateChain
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.kproperty.`in`
import com.mybatisflex.kotlin.extensions.mapper.deleteByCondition
import com.mybatisflex.kotlin.extensions.mapper.query
import com.mybatisflex.kotlin.extensions.wrapper.whereWith
import org.springframework.beans.BeanUtils
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional


@Service
class ModuleService(
    private val moduleMapper: ModuleMapper,
    private val moduleTemplateMapper: ModuleTemplateMapper,
    private val sceneMapper: SceneMapper
) {

    /**
     * 获取模块
     */
    @Transactional(readOnly = true)
    fun getModuleItem(sceneId: String, domain: String, lookup: String): Module? {
        return moduleMapper.query {
            whereWith {
                (Module::sceneId eq sceneId)
                    .and(Module::domain eq domain)
                    .and(Module::lookup eq lookup)
            }
        }.firstOrNull()
    }

    /**
     * 保存模块
     */
    @Transactional
    fun saveModuleItem(module: Module) {
        // 新模块配置（如字典生成的 AI_PROMPT）在场景尚无对应记录时，补齐主键与名称默认值
        if (module.profile.isBlank()) {
            module.profile = module.sceneId?.let { sceneId ->
                moduleMapper.listAllOfSceneDomain(sceneId, module.domain).firstOrNull()?.profile
            }?.takeIf { it.isNotBlank() } ?: Constants.Modules.DEFAULT_PROFILE
        }
        if (module.name.isNullOrBlank()) {
            module.name = module.lookup
        }
        // 判断是否已有模块,无则需要创建
        val hasModule = moduleMapper.update(module) > 0
        if (!hasModule) {
            moduleMapper.insert(module)
        }
    }


    /**
     * 查看模板下所有的预设方案
     */
    @Transactional(readOnly = true)
    fun listAllProfile(domain: String): Set<String> {
        // 更新
        val list = moduleTemplateMapper.query {
            select(ModuleTemplate::profile)
            whereWith {
                (ModuleTemplate::domain eq domain)
            }
        }
        return list.map {
            it.profile
        }.toSet()
    }

    /**
     * 列出[sceneId]下的模块树结构
     */
    internal fun listAllOfScene(sceneId: String, selectDisabled: Boolean = false): List<Module> {
        val moduleList = moduleMapper.listAllOfScene(sceneId)
        if (moduleList.isEmpty()) {
            return moduleList
        }
        val moduleDomainMap = moduleList.filter { !it.disabled || selectDisabled }.groupBy { it.domain }
        val rootModuleList = moduleDomainMap.values.mapNotNull { sameDomainList ->
            val rootModule = sameDomainList.firstOrNull { it.lookup == Constants.Modules.ROOT_LOOKUP }
            if (rootModule != null) {
                // 添加子模块
                rootModule.subModuleList = sameDomainList.filter { it.lookup != Constants.Modules.ROOT_LOOKUP }
            }
            rootModule
        }
        return rootModuleList
    }


    /**
     * 保存[sceneId]下的模块配置
     */
    internal fun saveModuleListOfScene(sceneId: String, newRootTemplateList: List<ModuleTemplate>) {
        val oldModuleList = this.listAllOfScene(sceneId, true)
        // 判断root template是否变化
        val oldRootTemplateMap = oldModuleList.associateBy { it.domain }.toMutableMap()


        val toDeleteModuleDomainList = mutableListOf<String>()
        val toAddRootTemplateList = mutableListOf<ModuleTemplate>()
        val toEnableModuleList = mutableListOf<String>()

        for (newRootTemplate in newRootTemplateList) {
            val oldRootTemplate = oldRootTemplateMap.remove(newRootTemplate.domain)
            if (oldRootTemplate == null) {
                toAddRootTemplateList.add(newRootTemplate)
            } else if (oldRootTemplate.profile != newRootTemplate.profile) {
                // profile不同，需要删除旧数据，添加新数据
                toDeleteModuleDomainList.add(oldRootTemplate.domain)
                toAddRootTemplateList.add(newRootTemplate)
            } else if (oldRootTemplate.disabled) {
                toEnableModuleList.add(oldRootTemplate.domain)
            }
        }
        // 剩下的置为无效，避免前端不小心保存丢失
        val toDisableModuleList = oldRootTemplateMap.values.map { it.domain }
        if (toDisableModuleList.isNotEmpty()) {
            UpdateChain.of(moduleMapper)
                .set(Module::disabled, true)
                .whereWith {
                    (Module::sceneId eq sceneId)
                        .and(
                            Module::domain `in` toDisableModuleList
                        )
                }.update()
        }
        // 删除旧profile数据
        if (toDeleteModuleDomainList.isNotEmpty()) {
            moduleMapper.deleteByCondition {
                (Module::sceneId eq sceneId)
                    .and(
                        Module::domain `in` toDeleteModuleDomainList
                    )
            }
        }
        // 激活
        if (toEnableModuleList.isNotEmpty()) {
            UpdateChain.of(moduleMapper)
                .set(Module::disabled, false)
                .whereWith {
                    (Module::sceneId eq sceneId)
                        .and(
                            Module::domain `in` toEnableModuleList
                        )
                }.update()
        }

        // 开始拷贝数据
        if (toAddRootTemplateList.isNotEmpty()) {
            val newModuleList = mutableListOf<Module>()
            for (newRootTemplate in toAddRootTemplateList) {
                val nowModuleList =
                    moduleTemplateMapper.listTemplateAsModule(newRootTemplate.domain, newRootTemplate.profile)
                nowModuleList.forEach {
                    it.sceneId = sceneId
                }
                if (nowModuleList.isNotEmpty()) {
                    newModuleList.addAll(nowModuleList)
                } else {
                    val newModule = Module()
                    BeanUtils.copyProperties(newRootTemplate, newModule)
                    newModule.sceneId = sceneId
                    newModuleList.add(newModule)
                }
            }
            moduleMapper.insertBatch(newModuleList)
        }


    }


    /**
     * 列出所有的根模板（其中查询出多个方案）
     */
    internal fun listAllRootTemplate(): List<ModuleTemplate> {
        val moduleTemplateList = moduleTemplateMapper.listAllRootTemplate()
        // 合并profile
        val moduleTemplateMap = moduleTemplateList
            .groupBy { it.domain }
        val rootTemplateList = moduleTemplateMap.values.map { templateList ->
            val moduleTemplate = templateList.first()
            moduleTemplate.logicProfileList = templateList.map { it.profile }
            moduleTemplate
        }
        return rootTemplateList
    }


    /**
     * 保存[domain]下的模板为[templateProfileToAdd]方案
     */
    @Transactional
    fun saveAsProfile(sceneId: String, domain: String, templateProfileToAdd: String) {
        val currentModuleList = moduleMapper.listAllOfSceneDomain(sceneId, domain).toMutableList()

        // 覆盖一下profile
        var needUpdateProfile = false
        currentModuleList.forEach {
            if (it.profile != templateProfileToAdd) {
                needUpdateProfile = true
                it.profile = templateProfileToAdd
            }
        }

        if (needUpdateProfile) {
            // module profile有不一致的情况将profile设置为templateProfileToAdd
            moduleMapper.updateProfile(sceneId, domain, templateProfileToAdd)
        }

        if (domain == Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN) {
            val scene = requireNotNull(sceneMapper.selectOneById(sceneId))
            currentModuleList.removeIf {
                it.domain == Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN
                        && it.lookup == Constants.Modules.MODULE_GENERAL_SYNC_YAML_LOOKUP
            }
            currentModuleList.add(ModuleTemplate().apply {
                this.domain = Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN
                lookup = Constants.Modules.MODULE_GENERAL_SYNC_YAML_LOOKUP
                profile = templateProfileToAdd
                name = Constants.Modules.MODULE_GENERAL_SYNC_YAML_LOOKUP
                desc = "通用同步配置"
                language = "yaml"
                code = scene.configuration
            })
        }
        // 直接强制刷新
        moduleTemplateMapper.deleteTemplateWith(domain, templateProfileToAdd)
        moduleTemplateMapper.insertBatch(currentModuleList)
    }


}
