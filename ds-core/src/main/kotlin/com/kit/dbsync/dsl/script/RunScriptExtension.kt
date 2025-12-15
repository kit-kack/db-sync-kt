package com.kit.dbsync.dsl.script

import com.kit.dbsync.core.CORE_PACKAGE
import com.kit.dbsync.core.action.AdvancedAction
import javax.script.ScriptEngine
import javax.script.ScriptEngineManager
import javax.script.SimpleBindings


private const val DSL_PACKAGE = "com.kit.dbsync.dsl"

private val defaultImportStatements = """
    import ${CORE_PACKAGE}.action.*
    import ${CORE_PACKAGE}.config.*
    import ${CORE_PACKAGE}.config.rule.*
    import ${CORE_PACKAGE}.config.rule.impl.*
    import ${CORE_PACKAGE}.gen.core.*
    import ${CORE_PACKAGE}.gen.result.*
    import ${CORE_PACKAGE}.gen.result.builder.*
    import ${CORE_PACKAGE}.gen.result.support.*
    import ${CORE_PACKAGE}.model.*
    import ${CORE_PACKAGE}.utils.*
    import ${DSL_PACKAGE}.*
    import ${DSL_PACKAGE}.support.*
    
""".trimIndent()

private val kotlinEngine: ScriptEngine = ScriptEngineManager().getEngineByName("kotlin")


fun AdvancedAction.runScript(script: String, attrs: Map<String, Any?>){
    // 构建context
    val context = ScriptContext(this, attrs)
    val bindings = SimpleBindings()
    bindings["context"] = context

    val finalScript = defaultImportStatements + "\n" + script
    kotlinEngine.eval(finalScript, bindings)
}


fun AdvancedAction.mockScriptContent(block: (ScriptContext)-> Unit){
    val context = ScriptContext(this)
    block(context)
}
