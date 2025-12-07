// Created by kitkack on 2025/12/7.
package com.kit.dbsync.web.model

import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.kproperty.`in`
import com.mybatisflex.kotlin.extensions.mapper.filter
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.springframework.stereotype.Service

@Table("db_sync_module")
open class Module : ModuleTemplate() {
    /**
     * scene id
     */
    @Id
    var sceneId: String? = null


    var subModuleList: List<Module> = emptyList()
}

@Mapper
interface ModuleMapper : BaseMapper<Module> {


    @Select("""
        select *
        from db_sync_module dsm
        where dsm.scene_id = #{sceneId}
    """)
    fun listAllOfScene(@Param("sceneId") sceneId: String): List<Module>
}


@Service
class ModuleService(
    private val moduleMapper: ModuleMapper,
    private val moduleTemplateMapper: ModuleTemplateMapper
){
    fun listAllOfScene(sceneId: String): List<Module> {
        val moduleList = moduleMapper.listAllOfScene(sceneId)
        if(moduleList.isEmpty()){
            return moduleList
        }
        val moduleParentKeySet: Set<String> = moduleList.asSequence()
            .filter { it.parentKey.isEmpty() }
            .map { it.key!! }
            .toSet()
        val moduleTemplateList = moduleTemplateMapper.filter {
            (ModuleTemplate::parentKey `in` moduleParentKeySet)
                .or(
                    (ModuleTemplate::key `in` moduleParentKeySet).and(ModuleTemplate::parentKey eq "")
                )
        }
        val moduleTemplateMap = moduleTemplateList.associateBy { it.key }
        moduleList.forEach {
            it.code = moduleTemplateMap[it.key]?.code
        }
        return moduleList
    }
}