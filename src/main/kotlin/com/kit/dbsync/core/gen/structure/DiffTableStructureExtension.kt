// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.gen.structure

import com.kit.dbsync.core.config.AdvancedAction
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.model.Table

/**
 * 查询表结构，差异生成ddl语句
 */
fun AdvancedAction.diffTableStructure(tableName: String){
    val sqlTemplate = this.configFlyweight.sqlTemplate
    val devTable = requireNotNull(sqlTemplate.viewTable(Env.DEV,tableName)){
        "开发库不存在${tableName}表，无法进行后续操作!"
    }
    val testTable = sqlTemplate.viewTable(Env.TEST,tableName).also {
        if(it == null){
            this.configFlyweight.triggerEvent(LogEvent("[${this.configFlyweight.profile}] 测试环境不存在${tableName}表，请手动创建!"))
            return
        }
    }!!
    this.manualDiffTableStructure(devTable,testTable)
}

/**
 * 手动提供表结构，差异生成ddl语句
 */
fun AdvancedAction.manualDiffTableStructure(devTable: Table, testTable: Table){
    internalDiffTableStructure(this,devTable,testTable)
}