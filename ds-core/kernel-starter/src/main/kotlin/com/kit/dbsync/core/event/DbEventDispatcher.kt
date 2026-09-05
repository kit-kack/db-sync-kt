package com.kit.dbsync.core.event

/**
 * db event发布者实现
 */
interface DbEventDispatcher {
    /**
     * 发布者事件
     */
    fun dispatch(event: DbEvent)

    /**
     * 添加监听者
     */
    fun addListener(listener: DbEventListener)

    /**
     * 移除监听者
     */
    fun removeListener(listener: DbEventListener)
}