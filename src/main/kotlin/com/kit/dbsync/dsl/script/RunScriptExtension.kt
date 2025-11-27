package com.kit.dbsync.dsl.script

import com.kit.dbsync.core.action.AdvancedAction
import javax.script.ScriptEngine
import javax.script.ScriptEngineManager
import javax.script.SimpleBindings

val kotlinEngine: ScriptEngine = ScriptEngineManager().getEngineByName("kotlin")
fun AdvancedAction.runScript(script: String){
    // 构建context
    val context = ScriptContext(this)
    val bindings = SimpleBindings()
    bindings["context"] = context

    kotlinEngine.eval(script, bindings)
}


fun AdvancedAction.mockScriptContent(block: (ScriptContext)-> Unit){
    val context = ScriptContext(this)
    block(context)
}
