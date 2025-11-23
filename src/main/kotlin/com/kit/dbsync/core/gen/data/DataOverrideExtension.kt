// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.config.AdvancedAction
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.Table

/**
 * 查询表数据，进行全表数据覆盖
 */
fun AdvancedAction.fullDataOverride(tableName: String){
    val sqlTemplate = this.configFlyweight.sqlTemplate
    val chain = this.chain(tableName)
    // 2-1.先清空表数据
    chain.collect(SqlType.TRUNCATE)
    // 2-2.插入所有数据
    chain.collect(SqlType.BATCH_INSERT_WITHOUT_DELETE,sqlTemplate.queryTableData(Env.DEV,tableName))

    chain.deal()
}

/**
 * 查询表数据，进行差异数据覆盖
 * @param isOnlyUpdateDiffValue 是否只更新差异值
 */
fun AdvancedAction.diffDataOverride(tableName: String,isOnlyUpdateDiffValue: Boolean){
    val sqlTemplate = this.configFlyweight.sqlTemplate
    val devTable = sqlTemplate.viewDevTable(tableName)
    // 0.先获取测试环境表,当不存在进行全表数据覆盖
    if(sqlTemplate.viewTable(Env.TEST,tableName) == null){
        this.fullDataOverride(tableName)
        return
    }
    val devData = sqlTemplate.queryTableData(Env.DEV,tableName)
    val testData = sqlTemplate.queryTableData(Env.TEST,tableName)
    // 上面已经是小写字段名的数据,无需再转换
    internalManualDiffDataOverride(this,devTable,devData,testData,isOnlyUpdateDiffValue)
}

/**
 * 根据提供的数据，手动进行差异数据覆盖
 */
fun AdvancedAction.manualDiffDataOverride(table: Table,devData: List<Row>){
    this.manualDiffDataOverride(table,convertDataRowFieldToLower(devData),emptyList(),false)
}


/**
 * 根据提供的数据，手动进行差异数据覆盖
 * @param isOnlyUpdateDiffValue 是否只更新差异值
 */
fun AdvancedAction.manualDiffDataOverride(table: Table,devData: List<Row>, testData: List<Row>,isOnlyUpdateDiffValue: Boolean){
    internalManualDiffDataOverride(this,table,convertDataRowFieldToLower(devData),convertDataRowFieldToLower(testData),isOnlyUpdateDiffValue)
}

/**
 * 将行数据的字段名转小写返回
 */
private fun convertDataRowFieldToLower(data: List<Row>): List<Row> {
    return data.map {
        val row = Row(it.tableRef)
        it.forEach { (key, value) ->
            row[key.lowercase()] = value
        }
        row
    }
}
