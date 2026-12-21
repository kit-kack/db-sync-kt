// Created by kitkack on 2025/12/23.
package com.kit.dbsync.ext.script

import com.kit.dbsync.core.CORE_PACKAGE
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.utils.Lookup
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import kotlin.script.experimental.api.*
import kotlin.script.experimental.host.StringScriptSource
import kotlin.script.experimental.jvm.dependenciesFromCurrentContext
import kotlin.script.experimental.jvm.jvm
import kotlin.script.experimental.jvmhost.BasicJvmScriptingHost

private const val EXT_PACKAGE = "com.kit.dbsync.ext"

private val defaultImportStatements = listOf(
    "kotlin.math.*",
    "kotlin.collections.*",
    "${CORE_PACKAGE}.action.*",
    "${CORE_PACKAGE}.config.*",
    "${CORE_PACKAGE}.config.rule.*",
    "${CORE_PACKAGE}.config.rule.impl.*",
    "${CORE_PACKAGE}.gen.core.*",
    "${CORE_PACKAGE}.result.*",
    "${CORE_PACKAGE}.result.builder.*",
    "${CORE_PACKAGE}.model.*",
    "${CORE_PACKAGE}.utils.*",
    "${EXT_PACKAGE}.*",
    "${EXT_PACKAGE}.usetable.*"
)

@Suppress("JavaIoSerializableObjectMustHaveReadResolve")
private object SafeScriptCompilationConfiguration : ScriptCompilationConfiguration({
    jvm {
        dependenciesFromCurrentContext(wholeClasspath = true)
    }
    defaultImports(defaultImportStatements)
    providedProperties.put(mapOf("context" to KotlinType(ScriptContext::class)))
})

private class ScriptCompileCache {
    // 缓存：脚本标识 → 编译后的脚本
    val scripts = ConcurrentHashMap<String, CompiledScript>()
}

class ScriptManager {
    private val host = BasicJvmScriptingHost()
    private val instanceCache = ScriptCompileCache()

    private fun cache(scope: ScriptCacheScope): ScriptCompileCache? = when (scope) {
        ScriptCacheScope.INSTANCE -> instanceCache
        ScriptCacheScope.GLOBAL -> globalCache
        ScriptCacheScope.ONCE -> null
    }

    private suspend fun compile(script: String): CompiledScript {
        val source = StringScriptSource(script)
        return host.compiler(source, SafeScriptCompilationConfiguration).valueOrThrow()
    }

    private suspend fun compileScript(
        script: String,
        uniqueId: String?,
        scope: ScriptCacheScope
    ): CompiledScript {
        if (scope == ScriptCacheScope.ONCE) {
            return compile(script)
        }
        val finalUniqueId = uniqueId ?: script
        val cache = checkNotNull(cache(scope))
        val cached = cache.scripts[finalUniqueId]
        if (cached != null) return cached
        return compileMutex.withLock {
            val cachedInLock = cache.scripts[finalUniqueId]
            if (cachedInLock != null) {
                cachedInLock
            } else {
                val result = compile(script)
                cache.scripts[finalUniqueId] = result
                result
            }
        }
    }

    /**
     * 执行脚本
     */
    suspend fun evalScript(
        script: String,
        context: ScriptContext,
        uniqueId: String? = null,
        scope: ScriptCacheScope = ScriptCacheScope.INSTANCE
    ): ResultWithDiagnostics<EvaluationResult> {
        val compiled = compileScript(script, uniqueId, scope)
        return host.evaluator(compiled, ScriptEvaluationConfiguration {
            providedProperties("context" to context)
        })
    }

    /**
     * 删除脚本缓存，同时清理当前实例缓存和全局缓存
     */
    fun deleteScriptCachePrefix(prefix: String) {
        runBlocking {
            compileMutex.withLock {
                removePrefix(instanceCache, prefix)
                removePrefix(globalCache, prefix)
            }
        }
    }

    /**
     * 清空指定级别的缓存
     */
    fun clearScriptCache(scope: ScriptCacheScope = ScriptCacheScope.INSTANCE) {
        if (scope == ScriptCacheScope.ONCE) return
        runBlocking {
            compileMutex.withLock {
                cache(scope)?.scripts?.clear()
            }
        }
    }

    companion object {
        private val compileMutex = Mutex()
        private val globalCache = ScriptCompileCache()

        /** 写入 configFlyweight.attrs 的 key */
        @JvmField
        val ATTR: Lookup<ConfigFlyweight, ScriptManager> = Lookup("脚本管理器")

        /**
         * 获取当前配置关联的 ScriptManager，不存在则创建
         */
        fun getOrCreate(configFlyweight: ConfigFlyweight): ScriptManager =
            configFlyweight.attrs.computeIfAbsent(ATTR) { ScriptManager() }

        /**
         * 删除全局缓存中指定前缀的脚本
         */
        @JvmStatic
        fun deleteGlobalScriptCachePrefix(prefix: String) {
            runBlocking {
                compileMutex.withLock {
                    removePrefix(globalCache, prefix)
                }
            }
        }

        /**
         * 清空全局缓存
         */
        @JvmStatic
        fun clearGlobalScriptCache() {
            runBlocking {
                compileMutex.withLock {
                    globalCache.scripts.clear()
                }
            }
        }

        private fun removePrefix(cache: ScriptCompileCache, prefix: String) {
            val iterator = cache.scripts.iterator()
            while (iterator.hasNext()) {
                val next = iterator.next()
                if (next.key.startsWith(prefix)) {
                    iterator.remove()
                }
            }
        }
    }
}
