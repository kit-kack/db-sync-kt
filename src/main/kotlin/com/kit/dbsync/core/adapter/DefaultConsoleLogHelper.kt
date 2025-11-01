package com.kit.dbsync.core.adapter

import com.kit.dbsync.core.config.ConfigFlyweightSpringHolder
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.event.SqlGenEvent
import com.kit.dbsync.core.sync.SyncEvent
import com.kit.kitool.console.color.Colorful
import org.springframework.context.annotation.Profile
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import java.awt.Color

/**
 * 简化线程名称
 */
fun currentThreadName(): String {
    val threadName = Thread.currentThread().name
    if(threadName.startsWith("ForkJoinPool.commonPool-worker-")){
        return threadName.substring(24)
    }
    return threadName
}

/**
 * 默认的事件处理器：控制台输出
 */
@Component
@Profile("core")
class DefaultConsoleLogHelper(private val configFlyweightSpringHolder: ConfigFlyweightSpringHolder) {

    @EventListener
    fun log(event: LogEvent){
        log(event.configFlyweightId,event.content,event.env)
    }

    @EventListener
    fun log(event: SqlGenEvent){
        event.result.forEach {
            log(event.configFlyweightId,"-- ${event.tableName} : ${it.sqlType.remark}")

            for(sql in it.sql.split("\n")){
                log(event.configFlyweightId,sql, sql = true)
            }
        }
    }

    @EventListener
    fun log(event: SyncEvent){
        val prefix = if(event.isDataOrElseStructure) "比较表数据" else "比较表结构"
        val suffix = if(event.isStartOrElseEnd) "开始" else "结束"
        this.log(event.configFlyweightId,"$prefix[${event.residueCount}/${event.totalCount}]$suffix: ${event.tableName}")
    }

    private fun log(configFlyweightId: String,message: String,env: Env? = null,sql: Boolean = false) {
        val configFlyweight = configFlyweightSpringHolder.getConfigFlyweight(configFlyweightId)
        val bgColor = if("light" == configFlyweight.genConfig["console-theme"]) Color(227, 247, 231)  else Color(43, 45, 48)
        val base = Colorful.of()
            .bgColor(bgColor)
            .append('[').fontColor(Color.RED).append(configFlyweight.profile).resetStyle()
        base.bgColor(bgColor).append("](${currentThreadName()})>>> ")
        if(sql){
            base.fontColor(Color(60,144,82))
        }
        val prefix = base.endWithStr()



        message.split("\n").forEach {
            val colorful = Colorful.of().append(prefix)
            colorful
                .bgColor(bgColor)
                .append(it)
                .appendNewLineSlot()
                .resetStyle()
                .endWithPrint()
        }
    }
}