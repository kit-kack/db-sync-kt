// Created by kitkack on 2026/7/5.
package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.ValueEqualsHelper
import com.kit.dbsync.core.utils.ifNotEmpty
import org.springframework.util.Assert

/**
 * 数据对比工具类，封装数据差异对比与分组覆盖逻辑。
 */
class DiffTool(private val configFlyweight: ConfigFlyweight) {

    /**
     * 对比配置
     */
    data class DiffConfig(
        val table: Table,
        val primaryKeys: List<String>? = null,
        val ignoreColumns: Set<String>? = null,
        val passFilter: ((TableRow) -> Boolean)? = null,
        val compareFunction: ((devRow: TableRow, testRow: TableRow) -> Boolean)? = null,
        val groupColumns: List<String> = emptyList(),
        val isConvertToInsertForUpdateSt: Boolean = false,
    )

    /**
     * 执行数据差异对比，返回收集结果的 [Chain]。
     */
    fun diff(
        devData: Collection<TableRow>,
        testData: Collection<TableRow>,
        config: DiffConfig,
    ): Chain {
        val table = config.table
        val logicPrimaryKeys = resolveLogicPrimaryKeys(table, emptyList())
        Assert.notEmpty(
            logicPrimaryKeys,
            "表${table.tableName}没有配置主键，无法进行数据对比（推荐使用全覆盖方式更新数据，或者在配置文件指定主键）"
        )
        table.lowerLogicPrimaryKeys.clear()
        table.lowerLogicPrimaryKeys.addAll(logicPrimaryKeys)

        val chain = Chain(table.tableName)
        val devRowMap = convertToRowMapByPrimaryKeys(devData, logicPrimaryKeys)
        val testRowMap = convertToRowMapByPrimaryKeys(testData, logicPrimaryKeys)

        val toInsertMap = mutableMapOf<String, TableRow>()
        val toUpdateList = mutableListOf<TableRow>()
        val compareColumnSet = resolveCompareColumnSet(table, emptySet())

        devRowMap.forEach { (lookupKey, devRow) ->
            val testRow = testRowMap.remove(lookupKey)
            if (!isRowPassed(devRow, config.passFilter)) {
                if (testRow == null) {
                    toInsertMap[lookupKey] = devRow
                } else {
                    val diffRow = diffRow(devRow, testRow, table, compareColumnSet, config.compareFunction)
                    if (diffRow != null) {
                        if (config.isConvertToInsertForUpdateSt) {
                            toInsertMap[lookupKey] = devRow
                        } else {
                            toUpdateList.add(diffRow)
                        }
                    }
                }
            }
        }

        val toDeleteList = testRowMap.values.filter {
            !isRowPassed(it, config.passFilter)
        }.toMutableList()

        // 处理分组数据覆盖
        if (config.groupColumns.isNotEmpty()) {
            handleGroupDataOverride(config, toInsertMap, toDeleteList, toUpdateList, table, devRowMap, chain)
        }

        toDeleteList.ifNotEmpty {
            chain.collect(SqlType.BATCH_DELETE, it)
        }
        toUpdateList.ifNotEmpty {
            chain.collect(SqlType.BATCH_UPDATE_DIFF, it)
        }
        toInsertMap.values.ifNotEmpty {
            chain.collect(SqlType.BATCH_INSERT, it)
        }
        return chain
    }

    private fun resolveLogicPrimaryKeys(table: Table, primaryKeys: List<String>): Collection<String> {
        if (primaryKeys.isNotEmpty()) {
            return primaryKeys.map { it.lowercase() }
        }
        return table.primaryKeys.map { it.lowercase() }
    }

    private fun resolveCompareColumnSet(table: Table, ignoreColumns: Set<String>): Set<String> {
        val lowerIgnoreSet = ignoreColumns.map { it.lowercase() }.toMutableSet()
        lowerIgnoreSet.addAll(configFlyweight.lowerIgnoreDiffColumns)
        return table.lowerColumnNameLookupMap.keys.subtract(lowerIgnoreSet)
    }

    private fun isRowPassed(tableRow: TableRow, passFilter: ((TableRow) -> Boolean)?): Boolean {
        return passFilter?.invoke(tableRow) == true
    }

    private fun convertToRowMapByPrimaryKeys(
        data: Collection<TableRow>,
        logicPrimaryKeys: Collection<String>,
    ): MutableMap<String, TableRow> {
        return data.associateBy { row ->
            val groupKey = logicPrimaryKeys.joinToString(Char.MAX_VALUE + "") {
                row[it].toString()
            }
            row.mappingKey = groupKey
            groupKey
        }.toMutableMap()
    }

    private fun diffRow(
        devTableRow: TableRow,
        testTableRow: TableRow,
        devTable: Table,
        compareColumnSet: Set<String>,
        compareFunction: ((devRow: TableRow, testRow: TableRow) -> Boolean)?,
    ): TableRow? {
        // 自定义比较器：返回 true 表示两行相等，无需生成差异
        if (compareFunction != null && compareFunction(devTableRow, testTableRow)) {
            return null
        }

        val tableRow = TableRow(devTable, devTableRow)
        compareColumnSet.forEach { lowerColumn ->
            val devValue = devTableRow.getValue(lowerColumn)
            val testValue = testTableRow.getValue(lowerColumn)
            if (!ValueEqualsHelper.canEquals(devValue, testValue)) {
                tableRow[lowerColumn] = devValue
            }
        }
        if (tableRow.isEmpty()) {
            return null
        }
        devTable.lowerLogicPrimaryKeys.forEach {
            tableRow[it] = devTableRow.getValue(it)
        }
        return tableRow
    }

    private fun handleGroupDataOverride(
        config: DiffConfig,
        toInsertMap: MutableMap<String, TableRow>,
        toDeleteList: MutableList<TableRow>,
        toUpdateList: MutableList<TableRow>,
        devTable: Table,
        devTableRowMap: Map<String, TableRow>,
        chain: Chain,
    ) {
        if (toInsertMap.isEmpty() && toDeleteList.isEmpty()) {
            return
        }

        val groupColumns = config.groupColumns.map { it.lowercase() }
        val changedGroups = mutableSetOf<List<Pair<String, Any?>>>()

        val collectGroup: (TableRow) -> Unit = { row ->
            val groupElements = groupColumns.map { it to row[it] }
            changedGroups.add(groupElements)
        }

        toInsertMap.values.forEach(collectGroup)
        toDeleteList.forEach(collectGroup)

        val toInsertInGroupMap = mutableMapOf<String, TableRow>()
        devTableRowMap.forEach { (lookupKey, devRow) ->
            val isInGroup = changedGroups.any { group ->
                group.all { (column, value) -> devRow[column] == value }
            }
            if (isInGroup) {
                toInsertMap.remove(lookupKey)
                toInsertInGroupMap[lookupKey] = devRow
            }
        }

        toDeleteList.removeIf { testRow ->
            changedGroups.any { group ->
                group.all { (column, value) -> testRow[column] == value }
            }
        }
        toUpdateList.removeIf { testRow ->
            val row = testRow.sourceTableRow ?: testRow
            changedGroups.any { group ->
                group.all { (column, value) -> row[column] == value }
            }
        }

        val groupDeleteTableRowList = changedGroups.map { group ->
            TableRow(devTable).apply {
                putAll(group)
            }
        }.groupBy {
            it.keys.joinToString("@")
        }

        groupDeleteTableRowList.values.forEach {
            chain.collect(SqlType.BATCH_DELETE_GROUP, it)
        }
        toInsertInGroupMap.values.ifNotEmpty {
            chain.collect(SqlType.BATCH_INSERT_WITHOUT_DELETE, it)
        }
    }
}
