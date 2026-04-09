package com.kit.dbsync.ext.script

import com.kit.dbsync.core.action.AdvancedAction
import kotlinx.coroutines.runBlocking
import java.util.function.Consumer

/**
 * 执行kotlin脚本
 * @param script 脚本内容
 * @param attrs 变量
 * @param uniqueId 唯一标识,用于查找kotlin脚本编译缓存，不传则以[script]内容为标识
 */
fun AdvancedAction.executeKotlinScript(
    script: String,
    attrs: Map<String, Any?>,
    uniqueId: String?
) {
    // 构建context
    val context = ScriptContext(this, attrs)

    try {
        runBlocking {
            ScriptManager.evalScript(script, context, uniqueId)
        }
    } catch (e: Exception) {
        throw RuntimeException("执行脚本异常：${e.message}", e)
    }
}

/**
 * mock执行kotlin脚本
 */
@Suppress("unused")
fun AdvancedAction.mockExecuteKotlinScript(block: Consumer<ScriptContext>) {
    // 构建context
    val context = ScriptContext(this)
    block.accept(context)
}