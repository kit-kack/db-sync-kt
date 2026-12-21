// Created by kitkack on 2025/12/8.
package com.kit.dbsync.web.api

import com.kit.dbsync.ext.script.ScriptManager
import com.kit.dbsync.web.auth.AdminVisit
import com.kit.dbsync.web.model.Module
import com.kit.dbsync.web.service.ModuleService
import com.kit.dbsync.web.support.Constants
import com.kit.dbsync.web.support.WebMisc
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/template")
class ModuleTemplateApiController(
    private val moduleService: ModuleService
) {

    /**
     * 查看模块代码
     */
    @PostMapping("/view")
    @AdminVisit
    fun viewModule(@RequestBody context: ScriptApiController.ExecuteContext): Module? {
        return moduleService.getModuleItem(context.sceneId, context.domain, context.lookup)
    }


    /**
     * 编辑模块代码
     */
    @PostMapping("/edit")
    @AdminVisit
    fun editModule(@RequestBody moduleEntity: Module) {
        moduleService.saveModuleItem(moduleEntity)
        // 清除编译缓存
        val uniqueId = WebMisc.genUniqueScriptId(
            sceneId = moduleEntity.sceneId!!,
            domain = moduleEntity.domain,
            lookup = moduleEntity.lookup
        )
        ScriptManager.deleteGlobalScriptCachePrefix(uniqueId)
    }

    /**
     * 查看模板下所有的预设方案
     */
    @GetMapping("/allProfile")
    @AdminVisit
    fun listAllProfile(@RequestParam domain: String): Set<String> {
        return moduleService.listAllProfile(domain)
    }


    /**
     * 编辑模块代码
     * @param templateProfileToAdd 是否另存为模板时的名称
     */
    @PostMapping("/saveAsProfile")
    @AdminVisit
    fun saveAsProfile(@RequestParam sceneId: String, @RequestParam domain: String, templateProfileToAdd: String) {
        check(templateProfileToAdd.isNotBlank() && Constants.Modules.DEFAULT_PROFILE != templateProfileToAdd) {
            "方案名称非法使用"
        }
        // 更新
        moduleService.saveAsProfile(sceneId, domain, templateProfileToAdd)
        // 清除编译缓存
        val uniqueId = WebMisc.genUniqueScriptId(
            sceneId = sceneId,
            domain = domain,
        )
        ScriptManager.deleteGlobalScriptCachePrefix(uniqueId)
    }


}
