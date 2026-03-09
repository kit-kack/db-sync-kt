// Created by kitkack on 2026/3/2.
package com.kit.dbsync.web.api


import com.kit.dbsync.web.configuration.SuperAdminVisit
import com.kit.dbsync.web.model.Config
import com.kit.dbsync.web.service.ConfigService
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/config")
class ConfigController(private val configService: ConfigService) {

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


}