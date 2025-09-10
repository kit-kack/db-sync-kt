// Created by kitkack on 2025/7/8.
package com.kit.dbsync.core.log

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.kitool.console.color.Colorful
import java.awt.Color


fun currentThreadName(): String {
    val threadName = Thread.currentThread().name
    if(threadName.startsWith("ForkJoinPool.commonPool-worker-")){
        return threadName.substring(24)
    }
    return threadName
}

fun ConfigFlyweight.log(message: String,env: Env? = null,sql: Boolean = false,resolveSchema: Boolean = false,exception: Exception? = null) {
    val bgColor = if("light" == this.genConfig["console-theme"]) Color(227, 247, 231)  else Color(43, 45, 48)
    val base = Colorful.of()
        .bgColor(bgColor)
        .append('[').fontColor(Color.RED).append(this.profile).resetStyle()
    base.bgColor(bgColor).append("](${currentThreadName()})>>> ")
    if(sql){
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
            .bgColor(bgColor)
            .append(str)
            .appendNewLineSlot()
            .resetStyle()
            .endWithPrint()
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