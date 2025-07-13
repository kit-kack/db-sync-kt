// Created by kitkack on 2025/7/8.
package com.kit.dbsync.log

import com.kit.dbsync.config.ConfigFlyweight
import com.kit.dbsync.config.Env
import com.kit.dbsync.config.SqlTemplate
import com.kit.kitool.console.color.Colorful
import java.awt.Color


fun currentThreadName(): String {
    val threadName = Thread.currentThread().name
    if(threadName.startsWith("ForkJoinPool.commonPool-worker-")){
        return threadName.substring(24)
    }
    return threadName
}

fun ConfigFlyweight.log(message: String,env: Env? = null,colorful: Boolean = false,resolveSchema: Boolean = false,exception: Exception? = null) {
    val base = Colorful.of()
        .append('[').fontColor(Color.RED).append(this.profile).resetStyle()
    base.append("](${currentThreadName()})>>> ")
    if(colorful){
        base.fontColor(Color(60,144,82))
    }
    val prefix = base.endWithStr()



    message.split("\n").forEach {
        var str = if(resolveSchema) this.sqlTemplate.resolveMessage(env!!,it) else it
        val colorful = Colorful.of().append(prefix)
        if(exception != null){
            colorful.fontColor(Color.RED)
            str += " " + exception.message
        }
        colorful
            .append(str)
            .resetStyle()
            .endWithPrintln()
    }
}

fun SqlTemplate.log(message: String,env: Env? = null, colorful: Boolean = false, resolveSchema: Boolean = false,exception: Exception? = null) {
    this.configFlyweight.log(message, env, colorful,resolveSchema,exception)
}

private fun SqlTemplate.resolveMessage(env: Env, message: String): String {
    val holder = if(env == Env.DEV) configFlyweight.devDatasourceHolder else configFlyweight.testDatasourceHolder
    val schema = holder.schema
    val result = message.replace(
        """
                \[\[(.*?)]]
            """.trimIndent().toRegex(),
        (if(schema == null) "$1" else "$schema.$1")+"(${env.name})"
    )
    return result
}