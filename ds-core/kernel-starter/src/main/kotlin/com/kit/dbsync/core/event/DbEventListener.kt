package com.kit.dbsync.core.event

import java.util.*

/**
 * DbEvent监听实现接口
 */
@FunctionalInterface
interface DbEventListener : EventListener {
    fun onEvent(event: DbEvent)
}