package com.kit.dbsync.core.event


/**
 * 文件事件
 */
class FileRefreshEvent private constructor(): DbEvent("file") {
    override fun log() = "已刷新文件LATEST标识"

    companion object {
        val INSTANCE = FileRefreshEvent()
    }
}