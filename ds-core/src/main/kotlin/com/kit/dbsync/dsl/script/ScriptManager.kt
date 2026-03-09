// Created by kitkack on 2025/12/23.
package com.kit.dbsync.dsl.script

import com.kit.dbsync.core.CORE_PACKAGE
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import kotlin.script.experimental.api.*
import kotlin.script.experimental.host.StringScriptSource
import kotlin.script.experimental.jvm.dependenciesFromCurrentContext
import kotlin.script.experimental.jvm.jvm
import kotlin.script.experimental.jvmhost.BasicJvmScriptingHost

private const val DSL_PACKAGE = "com.kit.dbsync.dsl"

private val defaultImportStatements = listOf(
    "kotlin.math.*",
    "kotlin.collections.*",
    "${CORE_PACKAGE}.action.*",
    "${CORE_PACKAGE}.config.*",
    "${CORE_PACKAGE}.config.rule.*",
    "${CORE_PACKAGE}.config.rule.impl.*",
    "${CORE_PACKAGE}.gen.core.*",
    "${CORE_PACKAGE}.gen.result.*",
    "${CORE_PACKAGE}.gen.result.builder.*",
    "${CORE_PACKAGE}.model.*",
    "${CORE_PACKAGE}.utils.*",
    "${DSL_PACKAGE}.*",
    "${DSL_PACKAGE}.support.*"
)

@Suppress("JavaIoSerializableObjectMustHaveReadResolve")
private object SafeScriptCompilationConfiguration : ScriptCompilationConfiguration({
    jvm {
        dependenciesFromCurrentContext(wholeClasspath = true)
    }
    defaultImports(defaultImportStatements)
    providedProperties.put(mapOf("context" to KotlinType(ScriptContext::class)))
})


object ScriptManager {
    // 缓存：脚本内容 → 编译后的脚本
    private val scriptCache = ConcurrentHashMap<String, CompiledScript>()
    private val mutex = Mutex()


    private val host = BasicJvmScriptingHost()

    private suspend fun compileScript(script: String, uniqueId: String?): CompiledScript {
        val finalUniqueId = uniqueId ?: script
        val cache = scriptCache[finalUniqueId]
        if (cache != null) return cache
        return mutex.withLock {
            val cache2 = scriptCache[finalUniqueId]
            if (cache2 != null) {
                cache2
            } else {
                val source = StringScriptSource(script)
                val result = host.compiler(source, SafeScriptCompilationConfiguration).valueOrThrow()
                scriptCache[finalUniqueId] = result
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
        uniqueId: String? = null
    ): ResultWithDiagnostics<EvaluationResult> {
        val compiled = compileScript(script, uniqueId)
        return host.evaluator(compiled, ScriptEvaluationConfiguration {
            providedProperties("context" to context)
        })
    }


    /**
     * 删除脚本缓存
     */
    fun deleteScriptCachePrefix(prefix: String) {
        runBlocking {
            mutex.withLock {
                val iterator = scriptCache.iterator()
                while (iterator.hasNext()) {
                    val next = iterator.next()
                    if (next.key.startsWith(prefix)) {
                        iterator.remove()
                    }
                }
            }
        }
    }


}