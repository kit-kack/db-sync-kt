// Created by kitkack on 2026/8/22.
package com.kit.dbsync.web.api

import com.kit.dbsync.web.auth.AdminVisit
import com.kit.dbsync.web.auth.UserVisit
import com.kit.dbsync.web.model.DbSyncInterceptor
import com.kit.dbsync.web.service.DbSyncInterceptorService
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/db-sync-interceptor")
class DbSyncInterceptorController(
    private val dbSyncInterceptorService: DbSyncInterceptorService,
) {

    /**
     * 获取拦截器配置列表
     */
    @AdminVisit
    @GetMapping("/list")
    fun list(): List<DbSyncInterceptor> {
        return dbSyncInterceptorService.list()
    }

    /**
     * 获取拦截器选项列表（不含 code），供普通用户下拉选择
     */
    @UserVisit
    @GetMapping("/options")
    fun options(): List<DbSyncInterceptorService.InterceptorOption> {
        return dbSyncInterceptorService.listOptions()
    }

    /**
     * 保存拦截器配置
     */
    @AdminVisit
    @PostMapping
    fun save(@RequestBody config: DbSyncInterceptor) {
        dbSyncInterceptorService.save(config)
    }

    /**
     * 更新拦截器排序
     */
    data class SortVo(
        val names: List<String>,
    )

    @AdminVisit
    @PostMapping("/sort")
    fun updateSort(@RequestBody sortVo: SortVo) {
        dbSyncInterceptorService.updateSort(sortVo.names)
    }

    /**
     * 删除拦截器配置
     */
    @AdminVisit
    @DeleteMapping("/{name}")
    fun delete(@PathVariable name: String) {
        dbSyncInterceptorService.delete(name)
    }
}
