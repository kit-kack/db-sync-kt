// Created by kitkack on 2026/3/2.
package com.kit.dbsync.web.api


import com.kit.dbsync.web.auth.SuperAdminVisit
import com.kit.dbsync.web.config.PlatformAiModelService
import com.kit.dbsync.web.model.Config
import com.kit.dbsync.web.service.AiPromptTemplateItem
import com.kit.dbsync.web.service.AiPromptTemplateService
import com.kit.dbsync.web.service.AiPromptTemplateVo
import com.kit.dbsync.web.service.ConfigService
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/config")
class ConfigController(
    private val configService: ConfigService,
    private val platformAiModelService: PlatformAiModelService,
    private val aiPromptTemplateService: AiPromptTemplateService,
) {

    /**
     * 获取配置
     */
    @SuperAdminVisit
    @GetMapping("/{item}")
    fun getConfig(@PathVariable item: String): Map<String, Any?> {
        return configService.getConfig(item)?.json ?: mapOf()
    }


    /**
     * 保存配置
     */
    @SuperAdminVisit
    @PostMapping
    fun saveConfig(@RequestBody config: Config) {
        configService.refreshConfig(config)
    }

    /**
     * 获取 AI 平台可用模型列表（OpenAI 兼容 GET {v1}/models）
     */
    @SuperAdminVisit
    @PostMapping("/ai/models")
    fun listAiModels(@RequestBody request: AiModelsRequest): Map<String, Any?> {
        return mapOf("models" to platformAiModelService.listModels(request.url, request.apiKey))
    }

    data class SaveAiPromptsRequest(
        val templates: List<AiPromptTemplateItem> = emptyList(),
    )

    /**
     * 获取全局 AI 提示词模板
     */
    @SuperAdminVisit
    @GetMapping("/ai/prompts")
    fun listAiPrompts(): List<AiPromptTemplateVo> {
        return aiPromptTemplateService.listTemplates()
    }

    /**
     * 保存全局 AI 提示词模板
     */
    @SuperAdminVisit
    @PostMapping("/ai/prompts")
    fun saveAiPrompts(@RequestBody request: SaveAiPromptsRequest): List<AiPromptTemplateVo> {
        return aiPromptTemplateService.saveTemplates(request.templates)
    }

    data class AiModelsRequest(
        val url: String? = null,
        val apiKey: String? = null,
    )
}
