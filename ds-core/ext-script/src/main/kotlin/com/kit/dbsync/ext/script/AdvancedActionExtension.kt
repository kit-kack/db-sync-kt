package com.kit.dbsync.ext.script

import com.kit.dbsync.core.action.AdvancedAction
import kotlinx.coroutines.runBlocking
import java.util.function.Function
import kotlin.script.experimental.api.ResultValue
import kotlin.script.experimental.api.valueOrThrow

/**
 * 执行kotlin脚本
 * @param script 脚本内容
 * @param attrs 变量
 * @param uniqueId 唯一标识,用于查找kotlin脚本编译缓存，不传则以[script]内容为标识
 * @param scope 脚本编译缓存级别
 */
@JvmOverloads
fun AdvancedAction.executeKotlinScript(
    script: String,
    attrs: Map<String, Any?>,
    uniqueId: String?,
    scope: ScriptCacheScope = ScriptCacheScope.INSTANCE
): Any? {
    // 构建context
    val context = ScriptContext(this, attrs)

    try {
        return runBlocking {
            val scriptManager = ScriptManager.getOrCreate(configFlyweight)
            val result = scriptManager.evalScript(script, context, uniqueId, scope)
                .valueOrThrow()
                .returnValue
            if(result is ResultValue.Value){
                result.value
            }else{
                null
            }
        }
    } catch (e: Exception) {
        throw RuntimeException("执行脚本异常：${e.message}", e)
    }
}

/**
 * mock执行kotlin脚本
 */
@Suppress("unused")
fun AdvancedAction.mockExecuteKotlinScript(block: Function<ScriptContext, Any?>): Any? {
    // 构建context
    val context = ScriptContext(this)
    return block.apply(context)
}
