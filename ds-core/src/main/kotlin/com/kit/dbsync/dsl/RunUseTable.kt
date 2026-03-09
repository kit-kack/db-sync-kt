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
    internal val topMockTable = MockTable("<ROOT>", this)
    internal val mockTableStack = ArrayDeque<MockTable>().also {
        it.add(topMockTable)
    }

    fun useTable(tableName: String): MockTable {
        return MockTable(tableName, runUseTable = this)
    }
}

fun AdvancedAction.runUseTable(
    env: Env = Env.DEV,
    mode: GenerateMode = GenerateMode.FULL,
    block: RunUseTable.() -> Unit
) {
    val run = RunUseTable()
    run.block()
    this.recursiveGenerate(run.topMockTable, env, mode)
}

private fun AdvancedAction.recursiveGenerate(mockTable: MockTable, env: Env, mode: GenerateMode) {
    val data = mockTable.children
    if (data.isEmpty()) {
        return;
    }
    // 进行分组
    val group = data.groupBy {
        it.tableName
    }
    group.forEach {
        val table = this.configFlyweight.sqlTemplate.viewTable(env, it.key)
            ?: throw IllegalStateException(env.name + "环境不存在表${it.key}")
        // 判断是否存在lookupKeys
        val isExistAnyRelatedKey =
            it.value.any { mockTable -> mockTable.internalLookupKeys.isNotEmpty() || mockTable.internalGroupKeys.isNotEmpty() }
        val devTableDataList = if (isExistAnyRelatedKey) {
            this.configFlyweight.sqlTemplate.queryTableData(env, it.key)
        } else {
            emptyList()
        }

        val matchedMap = mutableSetOf<TableRow>()
        val toCompareList = mutableListOf<TableRow>()

        // 先进行分组
        val groupMap = it.value.groupBy { mockTable ->
            mockTable.internalGroupKeys
        }
        for ((groupData, mockTableList) in groupMap) {
            val nonGroup = groupData.isEmpty()
            // 搜集devTableData中的数据
            val devGroupDataList = if (nonGroup) {
                devTableDataList
            } else {
                val list = devTableDataList.filter { devData ->
                    groupData.all { entry ->
                        devData[entry.key] == entry.value
                    }
                }
                // 添加到匹配组中
                matchedMap.addAll(list)
                list
            }

            for (mockTable in mockTableList) {
                // 匹配一行数据
                val matchedRow = matchRowByLookupKeys(mockTable, devGroupDataList)
                if (matchedRow != null && nonGroup) {
                    // 添加到匹配组中
                    matchedMap.add(matchedRow)
                }

                val finalRow = convertMockTableToTableRow(mockTable, matchedRow, table)

                // 初始化子节点
                mockTable.internalInitializer.forEach { initializer ->
                    initializer.accept(finalRow)
                    // 递归处理
                    this.recursiveGenerate(mockTable, env, mode)
                }
                toCompareList.add(finalRow)
            }
        }
        val testData = if (mode == GenerateMode.FULL) {
            emptyList()
        } else {
            matchedMap.toList()
        }
        this.output(this.manualDiffDataOverride(table, toCompareList, testData, false))
    }
}

private fun matchRowByLookupKeys(mockTable: MockTable, devDataList: List<TableRow>): TableRow? {
    if (mockTable.internalLookupKeys.isEmpty()) {
        return null
    }
    val list = devDataList.filter { devData ->
        mockTable.internalLookupKeys.all { entry ->
            devData[entry.key] == entry.value
        }
    }
    if (list.isEmpty()) {
        return null
    }
    check(list.size == 1) {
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
private fun convertMockTableToTableRow(mockTable: MockTable, devData: TableRow?, tableRef: Table): TableRow {
    val newRow = TableRow(tableRef)
    addLowercaseColumnValue(newRow, mockTable.internalGroupKeys)
    addLowercaseColumnValue(newRow, mockTable.internalLookupKeys)
    if (devData == null) {
        addLowercaseColumnValue(newRow, mockTable.internalOnlyDefaultUpdateColumns)
    } else {
        newRow.putAll(devData)
    }
    addLowercaseColumnValue(newRow, mockTable.internalForceUpdateColumns)
    return newRow
}

private fun addLowercaseColumnValue(row: TableRow, columns: MutableMap<String, Any?>) {
    columns.forEach {
        row[it.key.lowercase()] = it.value
    }
}