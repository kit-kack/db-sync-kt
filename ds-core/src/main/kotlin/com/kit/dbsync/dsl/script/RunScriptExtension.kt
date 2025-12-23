package com.kit.dbsync.dsl.script

import com.kit.dbsync.core.action.AdvancedAction

suspend fun AdvancedAction.runScript(script: String, attrs: Map<String, Any?>,uniqueId: String? = null){
    // 构建context
    val context = ScriptContext(this, attrs)

    ScriptManager.evalScript(script,context,uniqueId)
}


fun AdvancedAction.mockScriptContent(block: (ScriptContext)-> Unit){
    val context = ScriptContext(this)
    block(context)
}