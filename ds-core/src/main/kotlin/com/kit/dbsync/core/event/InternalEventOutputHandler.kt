package com.kit.dbsync.core.event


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
    fun log(event: DbEvent) {
        if (logger.isInfoEnabled(marker)) {
            logger.info(marker, "[db-sync] " + event.log())
        }
    }

}