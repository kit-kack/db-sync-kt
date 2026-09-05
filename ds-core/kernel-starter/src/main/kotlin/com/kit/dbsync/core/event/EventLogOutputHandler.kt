package com.kit.dbsync.core.event

import org.slf4j.LoggerFactory
import org.slf4j.MarkerFactory

class EventLogOutputHandler : DbEventListener {
    companion object {
        private val logger = LoggerFactory.getLogger(this::class.java)
        private val marker = MarkerFactory.getMarker("db-sync")
    }

    override fun onEvent(event: DbEvent) {
        if (event is SqlGenEvent) {
            return
        }
        if (logger.isInfoEnabled(marker)) {
            logger.info(marker, "[db-sync] " + event.log())
        }
    }
}