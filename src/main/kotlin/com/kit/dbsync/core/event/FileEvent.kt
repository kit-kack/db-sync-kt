package com.kit.dbsync.core.event


enum class FileEventType{
    /**
     * 刷新
     */
    REFRESH,
    /**
     * 创建开始
     */
    GENERATE_START,
    /**
     * 结束
     */
    END
}
/**
 * 文件事件
 */
class FileEvent(val type: FileEventType,val filename: String? = null) : DbEvent("file") {

    companion object {
        /**
         * 刷新
         */
        val REFRESH_EVENT = FileEvent(FileEventType.REFRESH)

        /**
         * 结束
         */
        val END_EVENT = FileEvent(FileEventType.END)
    }
}