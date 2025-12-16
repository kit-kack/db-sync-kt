// Created by kitkack on 2025/7/27.
package com.kit.dbsync.dsl

import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.dsl.support.FuncContext

@Suppress("UNUSED")
class RunUseTable : FuncContext() {
    internal val runStack = mutableListOf<MockTable>()
    internal val data = mutableListOf<MockTable>()

    fun useTable(tableName: String): MockTable {
        return MockTable(tableName, runUseTable = this)
    }
}

fun AdvancedAction.runUseTable(env: Env = Env.DEV,mode: GenerateMode = GenerateMode.FULL, block: RunUseTable.() -> Unit) {
    val run = RunUseTable()
    run.block()

    if(run.data.isEmpty()){
        return
    }
    // 进行分组
    val group = run.data.groupBy {
        it.tableName
    }
    group.forEach {
        val table =  this.configFlyweight.sqlTemplate.viewTable(env,it.key) ?: throw IllegalStateException(env.name+"环境不存在表${it.key}")
        // 判断是否存在lookupKeys
        val isExistAnyRelatedKey = it.value.any { mockTable -> mockTable.internalLookupKeys.isNotEmpty() || mockTable.internalGroupKeys.isNotEmpty() }
        val devTableDataList = if(isExistAnyRelatedKey){
            this.configFlyweight.sqlTemplate.queryTableData(env,it.key)
        }else{
            emptyList()
        }

        val matchedMap = mutableSetOf<TableRow>()
        val toCompareList = mutableListOf<TableRow>()

        // 先进行分组
        val groupMap = it.value.groupBy { mockTable ->
            mockTable.internalGroupKeys
        }
        for((groupData,mockTableList) in groupMap){
            val nonGroup = groupData.isEmpty()
            // 搜集devTableData中的数据
            val devGroupDataList = if(nonGroup){
                devTableDataList
            }else{
                val list = devTableDataList.filter { devData ->
                    groupData.all { entry ->
                        devData[entry.key] == entry.value
                    }
                }
                // 添加到匹配组中
                matchedMap.addAll(list)
                list
            }

            for(mockTable in mockTableList){
                // 匹配一行数据
                val matchedRow = matchRowByLookupKeys(mockTable,devGroupDataList)
                if(matchedRow != null && nonGroup){
                    // 添加到匹配组中
                    matchedMap.add(matchedRow)
                }
                toCompareList.add(convertMockTableToTableRow(mockTable,matchedRow,table))
            }
        }
        val testData = if(mode == GenerateMode.FULL){
            emptyList()
        }else{
            matchedMap.toList()
        }
        this.output(this.manualDiffDataOverride(table,toCompareList,testData,false))
    }
}

private fun matchRowByLookupKeys(mockTable: MockTable, devDataList: List<TableRow>): TableRow?{
    if(mockTable.internalLookupKeys.isEmpty()){
        return null
    }
    val list = devDataList.filter { devData ->
        mockTable.internalLookupKeys.all { entry ->
            devData[entry.key] == entry.value
        }
    }
    if(list.isEmpty()){
        return null
    }
    check(list.size == 1){
        val condition = mockTable.internalLookupKeys.entries.joinToString(",") {
            "${it.key}=${it.value}"
        }
        "表${mockTable.tableName}条件[${condition}]存在多个匹配数据"
    }
    return list.first()
}

/**
 * 填充属性转换成TableRow
 */
private fun convertMockTableToTableRow(mockTable: MockTable, devData: TableRow?,tableRef: Table): TableRow{
    val newRow = TableRow(tableRef)
    newRow.putAll(mockTable.internalGroupKeys)
    newRow.putAll(mockTable.internalLookupKeys)
    if(devData == null){
        newRow.putAll(mockTable.internalOnlyDefaultUpdateColumns)
    }else{
        newRow.putAll(devData)
    }

    newRow.putAll(mockTable.internalForceUpdateColumns)
    return newRow
}
