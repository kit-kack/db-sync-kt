package com.kit.dbsync.core.config.interceptor

import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.config.rule.impl.GenerateMode

open class InterceptorUsage(
    val interceptorName: String,
    val attrs: Map<String, Any?> = emptyMap()
)

class ValidInterceptorUsage(
    val interceptor: Interceptor,
    val attrs: Map<String, Any?> = emptyMap()
)


class InterceptorContext(
    val tableName: String,
    val attrs: Map<String, Any?> = emptyMap(),
    private val advancedAction: AdvancedAction,
) :
    AdvancedAction by advancedAction {
    val sqlTemplate = advancedAction.configFlyweight.sqlTemplate
}

interface Interceptor {

    /**
     * 是否拦截数据生成
     */
    fun handleDataGen(context: InterceptorContext,mode: GenerateMode): Boolean = false

    /**
     * 是否拦截结构生成
     */
    fun handleStructureGen(context: InterceptorContext,mode: GenerateMode): Boolean = false

}