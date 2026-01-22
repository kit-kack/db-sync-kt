package com.kit.dbsync.web.sync

import com.kit.dbsync.core.event.DbEvent

class RunningEvent: DbEvent("running"){
    override fun log() = "正在运行..."
}