// Created by kitkack on 2025/12/7.
package com.kit.dbsync.web.model

import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.web.configuration.AdminView
import com.kit.dbsync.web.configuration.GeneralView
import com.mybatisflex.annotation.Column
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import com.mybatisflex.core.service.IService
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.kproperty.`in`
import com.mybatisflex.kotlin.extensions.mapper.deleteByQuery
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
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
    var subModuleList: MutableList<Module> = mutableListOf()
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
        where dsm.scene_id = #{sceneId} and (dsm.key = #{key} or dsm.parent_key = #{key}) and dsm.profile = #{profile}
    """)
    fun listAllOfKeyProfile(@Param("sceneId") sceneId: String,@Param("key") key: String, @Param("profile") profile: String): List<Module>


    @Update("""
        update db_sync_module set profile = #{profile}
        where scene_id = #{sceneId} and (key = #{key} or parent_key = #{key})
    """)
    fun updateProfile(@Param("sceneId") sceneId: String,@Param("key") key: String, @Param("profile") profile: String): List<Module>
}


@Service
class ModuleService(
    private val moduleMapper: ModuleMapper,
    private val moduleTemplateMapper: ModuleTemplateMapper
): IService<Module> {
    override fun getMapper() = moduleMapper
    fun listAllOfScene(sceneId: String): List<Module> {
        val moduleList = moduleMapper.listAllOfScene(sceneId)
        if(moduleList.isEmpty()){
            return moduleList
        }
        val rootModuleMap = moduleList.asSequence()
            .filter { it.parentKey.isEmpty() }
            .associateBy { it.key!! }
        // 添加子节点
        moduleList.forEach {
            if(it.parentKey.isNotEmpty()){
                val parentModule = rootModuleMap[it.parentKey]
                parentModule?.subModuleList?.add(it)
            }
        }
        return moduleList
    }


    fun saveModuleListOfScene(sceneId: String,newRootTemplateList: List<ModuleTemplate>){
        val oldModuleList = this.listAllOfScene(sceneId)
        // 判断root template是否变化
        val oldRootTemplateMap = oldModuleList.filter { it.parentKey.isEmpty() }.associateBy {
            it.key!!
        }.toMutableMap()


        val toDeleteRootTemplateKeyList = mutableListOf<String>()
        val toAddRootTemplateList = mutableListOf<ModuleTemplate>()

        for(newRootTemplate in newRootTemplateList){
            val oldRootTemplate = oldRootTemplateMap.remove(newRootTemplate.key!!)
            if(oldRootTemplate == null){
                toAddRootTemplateList.add(newRootTemplate)
            }else if(oldRootTemplate.profile != newRootTemplate.profile){
                // profile不同，需要删除旧数据，添加新数据
                toDeleteRootTemplateKeyList.add(oldRootTemplate.key!!)
                toAddRootTemplateList.add(newRootTemplate)
            }
        }
        // 剩下的都是删除的
        toDeleteRootTemplateKeyList.addAll(oldRootTemplateMap.values.map { it.key!! })
        if(toDeleteRootTemplateKeyList.isNotEmpty()){
            moduleMapper.deleteByQuery {
                Module::sceneId eq sceneId
                Module::key `in` toDeleteRootTemplateKeyList
            }
        }

        // 开始拷贝数据
        if(toAddRootTemplateList.isNotEmpty()){
            val newModuleList = mutableListOf<Module>()
            for(newRootTemplate in toAddRootTemplateList){
                val nowModuleList = moduleTemplateMapper.listTemplateAsModule(newRootTemplate.key!!,newRootTemplate.profile)
                newModuleList.forEach {
                    it.sceneId = sceneId
                }
                newModuleList.addAll(nowModuleList)
            }
            moduleMapper.insertBatch(newModuleList)
        }


    }



    fun listAllRootTemplate(): List<ModuleTemplate>{
        val moduleTemplateList = moduleTemplateMapper.listAllRootTemplate()
        // 合并profile
        val moduleTemplateMap = moduleTemplateList
            .groupBy { it.key!! }
        val rootTemplateList = moduleTemplateMap.values.map { templateList ->
            val moduleTemplate = templateList.first()
            moduleTemplate.logicProfileList = templateList.map { it.profile }
            moduleTemplate
        }
        return rootTemplateList
    }


    /**
     * 编辑模块代码
     * @param templateProfileToAdd 是否另存为模板时的名称
     */
    @Transactional
    fun updateModule(moduleEntity: Module, templateProfileToAdd: String?){
        val noProfileBeforeUpdate = moduleEntity.profile.isEmpty()
        this.updateById(moduleEntity)
        if(templateProfileToAdd != null){
            val currentModuleList = moduleMapper.listAllOfKeyProfile(moduleEntity.sceneId!!, moduleEntity.key!!, moduleEntity.profile)

            // 覆盖一下profile
            currentModuleList.forEach {
                it.profile = templateProfileToAdd
            }

            if(noProfileBeforeUpdate){
                // module profile为空的情况将profile设置为templateProfileToAdd
                moduleMapper.updateProfile(moduleEntity.sceneId!!, moduleEntity.key!!, templateProfileToAdd)
            }
            // 直接强制刷新
            moduleTemplateMapper.deleteTemplateWith(moduleEntity.key!!, templateProfileToAdd)
            moduleTemplateMapper.insertBatch(currentModuleList)

        }
    }


}
