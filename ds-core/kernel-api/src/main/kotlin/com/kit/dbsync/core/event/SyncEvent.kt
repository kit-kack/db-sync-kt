package com.kit.dbsync.core.event


/**
 * 表同步事件
 */
class SyncEvent(
    val tableName: String,
    val isDataOrElseStructure: Boolean,
    val isStartOrElseEnd: Boolean,
    val residueCount: Int,
    val totalCount: Int
) : DbEvent("sync") {
    companion object {
        /**
         * 数据对比事件开始
         */
        fun ofDataStart(tableName: String, residueCount: Int, totalCount: Int) = SyncEvent(
            tableName,
            isDataOrElseStructure = true,
            isStartOrElseEnd = true,
            residueCount = residueCount,
            totalCount = totalCount
        )

        /**
         * 表结构对比事件开始
         */
        fun ofStructureStart(tableName: String, residueCount: Int, totalCount: Int) = SyncEvent(
            tableName,
            isDataOrElseStructure = false,
            isStartOrElseEnd = true,
            residueCount = residueCount,
            totalCount = totalCount
        )

        /**
         * 数据对比事件结束
         */
        fun ofDataEnd(tableName: String, residueCount: Int, totalCount: Int) = SyncEvent(
            tableName,
            isDataOrElseStructure = true,
            isStartOrElseEnd = false,
            residueCount = residueCount,
            totalCount = totalCount
        )

        /**
         * 表结构对比事件结束
         */
        fun ofStructureEnd(tableName: String, residueCount: Int, totalCount: Int) = SyncEvent(
            tableName,
            isDataOrElseStructure = false,
            isStartOrElseEnd = false,
            residueCount = residueCount,
            totalCount = totalCount
        )
    }

    override fun log(): String {
        val prefix = if (isDataOrElseStructure) "比较表数据" else "比较表结构"
        val suffix = if (isStartOrElseEnd) "开始" else "结束"
        return "$prefix[${residueCount}/${totalCount}]$suffix: $tableName"
    }
}

/**
 * schema 对象对比进度事件（触发器 / 函数 / 存储过程 / 视图 / 序列）。
 * 与按表计数的 [SyncEvent] 相互独立：前端把两者的已完成数、总数分别相加展示（如 410+4/410+4）。
 * @param kindName 对象类型名称，可为空（用于提前上报总数）
 * @param isStartOrElseEnd 是否开始
 * @param residueCount 已完成的对象类型数量
 * @param totalCount 本次参与对比的对象类型总数
 */
class SchemaObjectSyncEvent(
    val kindName: String,
    val isStartOrElseEnd: Boolean,
    val residueCount: Int,
    val totalCount: Int
) : DbEvent("schema-object-sync") {
    companion object {
        /**
         * 表任务开始前提前上报对象类型总数，让前端从 0 开始显示对象进度
         */
        fun ofInit(totalCount: Int) = SchemaObjectSyncEvent("schema对象", false, 0, totalCount)
    }

    override fun log(): String {
        val suffix = if (isStartOrElseEnd) "开始" else "结束"
        return "比较schema对象[$residueCount/$totalCount]$suffix: $kindName"
    }
}
