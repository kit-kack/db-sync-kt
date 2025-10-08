package com.kit.dbsync.web.event

import com.kit.dbsync.core.event.DbEvent

class RunningEvent: DbEvent("running"){
    companion object {
        val INSTANCE = RunningEvent()
    }
}