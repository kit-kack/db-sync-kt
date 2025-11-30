// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.sync

import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.gen.storage.useFileSqlStorage

/**
 * 使用FileWriterSqlStorage同步表结构和数据
 */
fun SqlTemplate.syncStructureAndDataWithFileWriter(){
    useFileSqlStorage {
        syncStructureAndData()
    }
}

/**
 * 同步表结构和数据
 */
fun AdvancedAction.syncStructureAndData(){
    internalSyncTableStructure(this.configFlyweight,this)
}
