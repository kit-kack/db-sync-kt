package com.kit.dbsync.core.event


enum class FileEventType {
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
class FileEvent(@Suppress("unused") val type: FileEventType, val filename: String? = null) : DbEvent("file") {
    override fun log(): String {
        return when (type) {
            FileEventType.REFRESH -> "已刷新文件LATEST标识"
            FileEventType.GENERATE_START -> "开始生成文件：$filename"
            FileEventType.END -> "写入文件完成"
        }
    }
}