// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.sync

import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.config.ConfigFlyweight


/**
 * 同步表结构和数据
 */
fun AdvancedAction.syncStructureAndData() {
    internalSyncTableStructure(this.configFlyweight, this, interrupt = {})
}

/**
 * 同步表结构和数据
 */
fun AdvancedAction.syncStructureAndData(interrupt: (ConfigFlyweight) -> Unit) {
    internalSyncTableStructure(this.configFlyweight, this, interrupt)
}