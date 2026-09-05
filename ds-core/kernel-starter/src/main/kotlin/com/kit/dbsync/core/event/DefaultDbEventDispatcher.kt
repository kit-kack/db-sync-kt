package com.kit.dbsync.core.event

import java.util.concurrent.ArrayBlockingQueue

class DefaultDbEventDispatcher : DbEventDispatcher {
    private val listeners = ArrayBlockingQueue<DbEventListener>(2)


    override fun dispatch(event: DbEvent) {
        for (listener in listeners) {
            listener.onEvent(event)
        }
    }

    override fun addListener(listener: DbEventListener) {
        listeners.add(listener)
    }

    override fun removeListener(listener: DbEventListener) {
        listeners.remove(listener)
    }
}