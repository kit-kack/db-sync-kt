package com.kit.dbsync.core.sync

import com.kit.dbsync.core.event.DbEvent


/**
 * 表同步事件
 */
class SyncEvent(val tableName: String,val isDataOrElseStructure: Boolean, val isStartOrElseEnd: Boolean, val residueCount: Int,val totalCount: Int) : DbEvent("sync"){
    companion object {
        /**
         * 数据对比事件开始
         */
        fun ofDataStart(tableName: String,residueCount: Int, totalCount: Int) = SyncEvent(tableName,
            isDataOrElseStructure = true,
            isStartOrElseEnd = true,
            residueCount = residueCount,
            totalCount = totalCount
        )
        /**
         * 表结构对比事件开始
         */
        fun ofStructureStart(tableName: String,residueCount: Int, totalCount: Int) = SyncEvent(tableName,
            isDataOrElseStructure = false,
            isStartOrElseEnd = true,
            residueCount = residueCount,
            totalCount = totalCount
        )
        /**
         * 数据对比事件结束
         */
        fun ofDataEnd(tableName: String,residueCount: Int, totalCount: Int) = SyncEvent(tableName,
            isDataOrElseStructure = true,
            isStartOrElseEnd = false,
            residueCount = residueCount,
            totalCount = totalCount
        )
        /**
         * 表结构对比事件结束
         */
        fun ofStructureEnd(tableName: String,residueCount: Int, totalCount: Int) = SyncEvent(tableName,
            isDataOrElseStructure = false,
            isStartOrElseEnd = false,
            residueCount = residueCount,
            totalCount = totalCount
        )
    }

}