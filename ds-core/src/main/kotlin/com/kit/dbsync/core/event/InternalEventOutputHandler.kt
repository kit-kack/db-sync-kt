package com.kit.dbsync.core.event


import com.kit.dbsync.core.sync.SyncEvent
import org.slf4j.LoggerFactory
import org.slf4j.MarkerFactory
import org.springframework.context.annotation.Profile
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component


/**
 * 内部默认的事件处理器：控制台输出
 */
@Component
@Profile("core")
internal class InternalEventOutputHandler {

    companion object {
        private val logger = LoggerFactory.getLogger(this::class.java)
        private val marker = MarkerFactory.getMarker("db-sync")
    }
    @EventListener
    fun log(event: LogEvent){
        if(logger.isInfoEnabled(marker)){
            logger.info(marker,event.content)
        }
    }

    @EventListener
    fun log(event: SqlGenEvent){
        if(logger.isInfoEnabled(marker)){
            event.result.forEach {
                logger.info(marker,"-- ${event.tableName} : ${it.sqlType.remark}\n${it.sql}")
            }
        }
    }

    @EventListener
    fun log(event: SyncEvent){
        if(logger.isInfoEnabled(marker)){
            val prefix = if(event.isDataOrElseStructure) "比较表数据" else "比较表结构"
            val suffix = if(event.isStartOrElseEnd) "开始" else "结束"
            logger.info("$prefix[${event.residueCount}/${event.totalCount}]$suffix: ${event.tableName}")
        }

    }
}