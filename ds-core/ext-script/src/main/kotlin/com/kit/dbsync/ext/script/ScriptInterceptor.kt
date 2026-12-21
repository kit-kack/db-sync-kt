// Created by kitkack on 2026/8/22.
package com.kit.dbsync.ext.script

import com.kit.dbsync.core.config.interceptor.Interceptor
import com.kit.dbsync.core.config.interceptor.InterceptorContext
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.result.StatementType

typealias ScriptInterceptorSupport = (StatementType, GenerateMode) -> String?

class ScriptInterceptor(
    val scope: ScriptCacheScope = ScriptCacheScope.INSTANCE,
    private val support: ScriptInterceptorSupport
): Interceptor {
    constructor(support: ScriptInterceptorSupport) : this(ScriptCacheScope.INSTANCE, support)

    /**
     * 是否拦截数据生成
     */
    override fun handleDataGen(
        context: InterceptorContext,
        mode: GenerateMode
    ): Boolean {
        return intercept(context, mode, StatementType.DML)
    }

    /**
     * 是否拦截结构生成
     */
    override fun handleStructureGen(
        context: InterceptorContext,
        mode: GenerateMode
    ): Boolean {
        return intercept(context, mode, StatementType.DDL)
    }

    private fun intercept(
        context: InterceptorContext,
        mode: GenerateMode,
        statementType: StatementType
    ): Boolean {
        val script = support(statementType, mode)
        if (script.isNullOrBlank()) {
            return false
        }
        val attrs = mutableMapOf<String, Any?>()
        attrs.putAll(context.attrs)
        attrs["tableName"] = context.tableName
        attrs["mode"] = mode.toString()
        attrs["statementType"] = statementType.toString()
        val result = context.executeKotlinScript(script, attrs, uniqueId = null, scope = scope)
        return result == true
    }
}
