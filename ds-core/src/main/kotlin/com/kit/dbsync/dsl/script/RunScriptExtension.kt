package com.kit.dbsync.dsl.script

import com.kit.dbsync.core.action.AdvancedAction

suspend fun AdvancedAction.runScript(script: String, attrs: Map<String, Any?>, uniqueId: String? = null) {
    // 构建context
    val context = ScriptContext(this, attrs)

    try {
        ScriptManager.evalScript(script, context, uniqueId)
    } catch (e: Exception) {
        throw RuntimeException("执行脚本异常：${e.message}", e)
    }
}


fun AdvancedAction.mockScriptContent(block: (ScriptContext) -> Unit) {
    val context = ScriptContext(this)
    block(context)
}