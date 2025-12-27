// Created by kitkack on 2025/12/8.
package com.kit.dbsync.web.api

import com.kit.dbsync.dsl.script.ScriptManager
import com.kit.dbsync.web.configuration.AdminVisit
import com.kit.dbsync.web.model.Module
import com.kit.dbsync.web.model.ModuleService
import com.kit.dbsync.web.model.ModuleTemplate
import com.kit.dbsync.web.model.ModuleTemplateMapper
import com.kit.dbsync.web.support.genUniqueId
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.mapper.query
import com.mybatisflex.kotlin.extensions.wrapper.whereWith
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/template")
class ModuleTemplateApiController(
    private val moduleService: ModuleService,
    private val moduleTemplateMapper: ModuleTemplateMapper
) {

    /**
     * 查看模块代码
     */
    @PostMapping("/view")
    @AdminVisit
    fun viewModule(@RequestBody context: ScriptApiController.ExecuteContext): Module? {
        // 更新
        return moduleService.mapper.query {
            whereWith {
                (Module::sceneId eq context.sceneId)
                    .and(Module::domain eq context.domain)
                    .and(Module::lookup eq context.lookup)
            }
        }.firstOrNull()
    }


    /**
     * 编辑模块代码
     */
    @PostMapping("/edit")
    @AdminVisit
    fun editModule(@RequestBody moduleEntity: Module){
        // 判断是否已有模块,无则需要创建
        val hasModule = moduleService.updateById(moduleEntity)
        if(!hasModule){
            moduleService.save(moduleEntity)
        }
        // 清除编译缓存
        val uniqueId = ScriptManager.genUniqueId(
            sceneId = moduleEntity.sceneId!!,
            domain = moduleEntity.domain,
            lookup = moduleEntity.lookup
        )
        ScriptManager.deleteScriptCachePrefix(uniqueId)
    }

    /**
     * 编辑模块代码
     * @param templateProfileToAdd 是否另存为模板时的名称
     */
    @GetMapping("/allProfile")
    @AdminVisit
    fun listAllProfile(@RequestParam domain: String): Set<String>{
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
     * 编辑模块代码
     * @param templateProfileToAdd 是否另存为模板时的名称
     */
    @PostMapping("/saveAsProfile")
    @AdminVisit
    fun saveAsProfile(@RequestParam sceneId: String, @RequestParam domain: String, templateProfileToAdd: String){
        check(templateProfileToAdd.isNotBlank() && "DEFAULT".equals(templateProfileToAdd)){
            "方案名称非法使用"
        }
        // 更新
        moduleService.saveAsProfile(sceneId, domain, templateProfileToAdd)
        // 清除编译缓存
        val uniqueId = ScriptManager.genUniqueId(
            sceneId = sceneId,
            domain = domain,
        )
        ScriptManager.deleteScriptCachePrefix(uniqueId)
    }


}
