// Created by kitkack on 2025/12/8.
package com.kit.dbsync.web.api

import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.web.configuration.AdminVisit
import com.kit.dbsync.web.configuration.GeneralView
import com.kit.dbsync.web.model.Module
import com.kit.dbsync.web.model.ModuleService
import com.kit.dbsync.web.model.ModuleTemplate
import com.kit.dbsync.web.model.ModuleTemplateMapper
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.mapper.deleteByQuery
import com.mybatisflex.kotlin.extensions.mapper.query
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/template")
class ModuleTemplateApiController(
    private val moduleService: ModuleService,
    private val moduleTemplateMapper: ModuleTemplateMapper
) {

    @GetMapping("/all")
    @AdminVisit
    @JsonView(GeneralView::class)
    fun listAll(): List<ModuleTemplate>{
        return moduleService.listAllRootTemplate()
    }

    /**
     * 查看模块代码
     */
    @GetMapping("/edit")
    @AdminVisit
    fun viewModule(@RequestBody context: ScriptApiController.ExecuteContext): Module? {
        // 更新
        return moduleService.mapper.query {
            Module::sceneId eq context.sceneId
            Module::parentKey eq context.parentKey
            Module::key eq context.key
        }.firstOrNull()
    }


    /**
     * 编辑模块代码
     * @param templateProfileToAdd 是否另存为模板时的名称
     */
    @PostMapping("/edit")
    @AdminVisit
    fun editModule(@RequestBody moduleEntity: Module, templateProfileToAdd: String?){
        // 更新
        moduleService.updateModule(moduleEntity, templateProfileToAdd)
    }

    @DeleteMapping("/delete")
    @AdminVisit
    fun deleteTemplate(@RequestParam key: String , @RequestParam profile: String? ){
        moduleTemplateMapper.deleteByQuery {
            ModuleTemplate::key eq key
            if(profile != null){
                ModuleTemplate::profile eq profile
            }
        }
    }


}
