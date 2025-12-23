// Created by kitkack on 2025/12/7.
package com.kit.dbsync.web.model

import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.web.configuration.AdminView
import com.kit.dbsync.web.configuration.GeneralView
import com.kit.dbsync.web.support.Constants
import com.mybatisflex.annotation.Column
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import com.mybatisflex.core.service.IService
import com.mybatisflex.core.update.UpdateChain
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.kproperty.`in`
import com.mybatisflex.kotlin.extensions.mapper.deleteByCondition
import com.mybatisflex.kotlin.extensions.wrapper.whereWith
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
import org.springframework.beans.BeanUtils
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Table("db_sync_module")
open class Module : ModuleTemplate(){
    /**
     * scene id
     */
    @Id
    @JsonView(AdminView::class)
    var sceneId: String? = null

    @JsonView(GeneralView::class)
    @Column(ignore = true)
    var subModuleList: List<Module> = mutableListOf()

    @JsonView(AdminView::class)
    var disabled: Boolean = false
}

@Mapper
interface ModuleMapper : BaseMapper<Module> {


    @Select("""
        select *
        from db_sync_module dsm
        where dsm.scene_id = #{sceneId}
    """)
    fun listAllOfScene(@Param("sceneId") sceneId: String): List<Module>


    @Select("""
        select *
        from db_sync_module dsm
        where dsm.scene_id = #{sceneId} and dsm.domain = #{domain}
    """)
    fun listAllOfSceneDomain(@Param("sceneId") sceneId: String,@Param("domain") domain: String): List<ModuleTemplate>


    @Update("""
        update db_sync_module set profile = #{profile}
        where scene_id = #{sceneId} and domain = #{domain}
    """)
    fun updateProfile(@Param("sceneId") sceneId: String,@Param("domain") domain: String, @Param("profile") profile: String)
}


@Service
class ModuleService(
    private val moduleMapper: ModuleMapper,
    private val moduleTemplateMapper: ModuleTemplateMapper,
    private val sceneMapper: SceneMapper
): IService<Module> {
    override fun getMapper() = moduleMapper

    /**
     * 列出[sceneId]下的模块树结构
     */
    fun listAllOfScene(sceneId: String,selectDisabled: Boolean = false): List<Module> {
        val moduleList = moduleMapper.listAllOfScene(sceneId)
        if(moduleList.isEmpty()){
            return moduleList
        }
        val moduleDomainMap = moduleList.filter { !it.disabled || selectDisabled }.groupBy { it.domain }
        val rootModuleList = moduleDomainMap.values.mapNotNull { sameDomainList ->
            val rootModule = sameDomainList.firstOrNull { it.lookup == Constants.Modules.ROOT_LOOKUP }
            if(rootModule != null){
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
    fun saveModuleListOfScene(sceneId: String,newRootTemplateList: List<ModuleTemplate>){
        val oldModuleList = this.listAllOfScene(sceneId,true)
        // 判断root template是否变化
        val oldRootTemplateMap = oldModuleList.associateBy { it.domain }.toMutableMap()


        val toDeleteModuleDomainList = mutableListOf<String>()
        val toAddRootTemplateList = mutableListOf<ModuleTemplate>()
        val toEnableModuleList = mutableListOf<String>()

        for(newRootTemplate in newRootTemplateList){
            val oldRootTemplate = oldRootTemplateMap.remove(newRootTemplate.domain)
            if(oldRootTemplate == null){
                toAddRootTemplateList.add(newRootTemplate)
            }else if(oldRootTemplate.profile != newRootTemplate.profile){
                // profile不同，需要删除旧数据，添加新数据
                toDeleteModuleDomainList.add(oldRootTemplate.domain)
                toAddRootTemplateList.add(newRootTemplate)
            }else if(oldRootTemplate.disabled){
                toEnableModuleList.add(oldRootTemplate.domain)
            }
        }
        // 剩下的置为无效，避免前端不小心保存丢失
        val toDisableModuleList = oldRootTemplateMap.values.map { it.domain }
        if(toDisableModuleList.isNotEmpty()){
            UpdateChain.of(moduleMapper)
                .set(Module::disabled,true)
                .whereWith {
                    (Module::sceneId eq sceneId)
                        .and(
                            Module::domain `in` toDisableModuleList
                        )
                }.update()
        }
        // 删除旧profile数据
        if(toDeleteModuleDomainList.isNotEmpty()){
            moduleMapper.deleteByCondition {
                (Module::sceneId eq sceneId)
                    .and(
                        Module::domain `in` toDeleteModuleDomainList
                    )
            }
        }
        // 激活
        if(toEnableModuleList.isNotEmpty()){
            UpdateChain.of(moduleMapper)
                .set(Module::disabled,false)
                .whereWith {
                    (Module::sceneId eq sceneId)
                        .and(
                            Module::domain `in` toEnableModuleList
                        )
                }.update()
        }

        // 开始拷贝数据
        if(toAddRootTemplateList.isNotEmpty()){
            val newModuleList = mutableListOf<Module>()
            for(newRootTemplate in toAddRootTemplateList){
                val nowModuleList = moduleTemplateMapper.listTemplateAsModule(newRootTemplate.domain,newRootTemplate.profile)
                nowModuleList.forEach {
                    it.sceneId = sceneId
                }
                if(nowModuleList.isNotEmpty()){
                    newModuleList.addAll(nowModuleList)
                }else{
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
    fun listAllRootTemplate(): List<ModuleTemplate>{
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
    fun saveAsProfile(sceneId: String,domain: String, templateProfileToAdd: String){
        val currentModuleList = moduleMapper.listAllOfSceneDomain(sceneId, domain).toMutableList()

        // 覆盖一下profile
        var needUpdateProfile = false
        currentModuleList.forEach {
            if(it.profile != templateProfileToAdd){
                needUpdateProfile = true
                it.profile = templateProfileToAdd
            }
        }

        if(needUpdateProfile){
            // module profile有不一致的情况将profile设置为templateProfileToAdd
            moduleMapper.updateProfile(sceneId, domain, templateProfileToAdd)
        }

        if(domain == Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN){
            val scene = requireNotNull(sceneMapper.selectOneById(sceneId))
            currentModuleList.removeIf {
                it.domain == Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN
                 && it.lookup == Constants.Modules.MODULE_GENERAL_SYNC_LOOKUP
            }
            currentModuleList.add(ModuleTemplate().apply {
                this.domain = Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN
                lookup = Constants.Modules.MODULE_GENERAL_SYNC_LOOKUP
                profile = templateProfileToAdd
                name = Constants.Modules.MODULE_GENERAL_SYNC_LOOKUP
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
