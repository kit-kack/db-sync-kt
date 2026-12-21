// Created by kitkack on 2026/8/22.
package com.kit.dbsync.web.service


import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.result.StatementType
import com.kit.dbsync.ext.script.ScriptCacheScope
import com.kit.dbsync.ext.script.ScriptInterceptor
import com.kit.dbsync.web.model.DbSyncInterceptor
import com.kit.dbsync.web.model.DbSyncInterceptorMapper
import com.mybatisflex.kotlin.extensions.kproperty.eq
import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * 拦截器配置服务
 */
@Service
class DbSyncInterceptorService(
    private val dbSyncInterceptorMapper: DbSyncInterceptorMapper,
) {

    /**
     * 获取拦截器配置列表
     */
    @Transactional(readOnly = true)
    fun list(): List<DbSyncInterceptor> {
        return dbSyncInterceptorMapper.selectAll()
            .sortedWith(compareBy({ it.sort ?: Int.MAX_VALUE }, { it.name }))
    }

    /**
     * 保存拦截器配置，存在则更新，不存在则新增；支持通过 rawName 重命名
     */
    @Transactional
    @CacheEvict(cacheNames = [INTERCEPTOR_CACHE_NAME], allEntries = true)
    fun save(config: DbSyncInterceptor) {
        val name = config.name?.trim() ?: ""
        require(name.isNotBlank()) { "拦截器名称不能为空" }
        require(name.length <= 32) { "拦截器名称长度不能超过32个字符" }

        val originalName = config.rawName?.trim()?.takeIf { it.isNotEmpty() } ?: name
        config.name = name
        config.rawName = null
        config.sort = config.sort ?: 0
        config.code = config.code ?: emptyMap()
        config.params = config.params ?: emptyMap()

        if (originalName != name) {
            check(dbSyncInterceptorMapper.selectCountByCondition(DbSyncInterceptor::name eq name) == 0L) {
                "拦截器名称已存在"
            }
            dbSyncInterceptorMapper.deleteByCondition(DbSyncInterceptor::name eq originalName)
            dbSyncInterceptorMapper.insert(config)
            return
        }

        val count = dbSyncInterceptorMapper.update(config)
        if (count == 0) {
            dbSyncInterceptorMapper.insert(config)
        }
    }

    /**
     * 删除拦截器配置
     */
    @Transactional
    @CacheEvict(cacheNames = [INTERCEPTOR_CACHE_NAME], allEntries = true)
    fun delete(name: String) {
        require(name.isNotBlank()) { "拦截器名称不能为空" }
        check(dbSyncInterceptorMapper.deleteByCondition(DbSyncInterceptor::name eq name) > 0) {
            "拦截器配置不存在或删除失败"
        }
    }

    /**
     * 按给定名称顺序更新排序值
     */
    @Transactional
    @CacheEvict(cacheNames = [INTERCEPTOR_CACHE_NAME], allEntries = true)
    fun updateSort(names: List<String>) {
        names.forEachIndexed { index, name ->
            val config = dbSyncInterceptorMapper.selectOneByCondition(DbSyncInterceptor::name eq name)
                ?: return@forEachIndexed
            config.sort = index
            dbSyncInterceptorMapper.update(config)
        }
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = [INTERCEPTOR_CACHE_NAME])
    fun getAllScriptInterceptors(): List<Pair<String, ScriptInterceptor>> {
        return list().mapNotNull { config ->
            val interceptorName = config.name ?: return@mapNotNull null
            val code = config.code ?: emptyMap()
            interceptorName.lowercase() to ScriptInterceptor(scope = ScriptCacheScope.GLOBAL) { statementType, mode ->
                code[interceptorCodeKey(statementType, mode)]
            }
        }
    }


    /**
     * 拦截器选项，不暴露 code
     */
    data class InterceptorOption(
        val name: String,
        val params: Map<String, String>?,
        val description: String?,
    )

    /**
     * 获取拦截器选项列表（不含 code），供普通用户下拉选择
     */
    @Transactional(readOnly = true)
    fun listOptions(): List<InterceptorOption> {
        return list().map { InterceptorOption(it.name ?: "", it.params, it.description) }
    }

    companion object {
        /**
         * 根据语句类型与生成模式解析 code 字段的 key
         */
        fun interceptorCodeKey(statementType: StatementType, mode: GenerateMode): String {
            return when (statementType) {
                StatementType.DML -> "data"
                StatementType.DDL -> "structure"
                else -> error("not support $statementType")
            } + "-${mode.name.lowercase()}"
        }

        internal const val INTERCEPTOR_CACHE_NAME = "dbsync_interceptor_cache"
    }
}
