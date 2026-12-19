// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.action.DefaultSqlChannel
import com.kit.dbsync.core.action.DiffContext
import com.kit.dbsync.core.action.SqlChannel
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.rule.impl.*
import com.kit.dbsync.core.diff.DataDiffCollector
import com.kit.dbsync.core.diff.diffRecorderOrNull
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.gen.data.loader.DataLoader
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.ValueCmpHelper
import com.kit.dbsync.core.utils.ValueEqualsHelper
import com.kit.dbsync.core.utils.ifNotEmpty

/**
 * 内部全量覆盖
 *
 * 数据由调用方提供（[dataLoader]的生命周期也由调用方管理），
 * 数据范围（例如`FilterRule`的条件）已在构造加载器时确定。
 */
internal fun internalFullDataOverride(
    diffContext: DiffContext,
    dataLoader: DataLoader,
    channel: SqlChannel
): Long {
    // 2-1.先清空表数据
    channel.collect(SqlType.TRUNCATE)

    // 触发内部加载
    val count = dataLoader.count()
    if (count > 0L) {
        // 2-2.过滤跳过行后插入所有数据
        val passRuleList = diffContext.tableRuleSupplier.supplyRules(PassRule::class)

        dataLoader.fetch().forEach {
            if (!isRowPassed(it, diffContext, passRuleList)) {
                channel.collect(SqlType.INSERT, it)
            }
        }
    }
    return count
}


/**
 * 内部数据diff实现
 */
internal fun internalManualDiffDataOverride(
    configFlyweight: ConfigFlyweight,
    table: Table,
    devDataLoader: DataLoader,
    testDataLoader: DataLoader,
    diffContext: DiffContext,
    sqlChannel: SqlChannel
) {
    val devCount = devDataLoader.count()
    val testCount = testDataLoader.count()
    val diffRecorder = configFlyweight.diffRecorderOrNull()
    val diffCollector = diffRecorder?.let { DataDiffCollector(table.tableName.lowercase(), it) }
    configFlyweight.triggerEvent(
        LogEvent("数据对比[${table.tableName}] 数据量级: dev=$devCount 行, test=$testCount 行")
    )

    // 生成sql工具
    val callback = GroupSqlChannelCallback(
        diffContext,
        (devCount + testCount) / 2,
        devDataLoader
    )
    if (sqlChannel is DefaultSqlChannel) {
        sqlChannel.callbackList.add(callback)
    }


    val passRuleList = diffContext.tableRuleSupplier.supplyRules(PassRule::class)
    val lowerTableColumnCompareSet = getTableLowerCompareColumnList(configFlyweight, diffContext, table)
    val updateStatementMode = getFinalUpdateStatementMode(diffContext)

    // 需要根据主键排序
    val lowerLogicPrimaryKeys = obtainLogicPrimaryKeys(table, diffContext)
    val devSortedDataLoader = devDataLoader.withOrder(lowerLogicPrimaryKeys)
    val testSortedDataLoader = testDataLoader.withOrder(lowerLogicPrimaryKeys)


    // 开始diff
    val devSortedDataIterator = devSortedDataLoader.fetch()
    val testSortedDataIterator = testSortedDataLoader.fetch()
    var nowDevRow = devSortedDataIterator.nextRowOrNull()
    var nowTestRow = testSortedDataIterator.nextRowOrNull()
    while (true) {
        if (nowDevRow != null) {
            // 先对dev数据进行过滤
            if (isRowPassed(nowDevRow, diffContext, passRuleList)) {
                nowDevRow = devSortedDataIterator.nextRowOrNull()
                continue
            }
        }
        if (nowTestRow != null) {
            // 先对test数据进行过滤
            if (isRowPassed(nowTestRow, diffContext, passRuleList)) {
                nowTestRow = testSortedDataIterator.nextRowOrNull()
                continue
            }
        }
        if (nowDevRow == null) {
            if (nowTestRow == null) {
                // 都没有数据了，结束
                break
            }
            // 后续的测试数据，在开发库中都不存在，直接删除
            sqlChannel.collect(SqlType.DELETE, nowTestRow to lowerLogicPrimaryKeys)
            diffCollector?.recordDeleted(nowTestRow, lowerLogicPrimaryKeys, table.lowerColumnNameLookupMap.keys)
            nowTestRow = testSortedDataIterator.nextRowOrNull()
        } else {
            if (nowTestRow == null) {
                // 后续的开发数据，在测试库中都不存在，需要直接插入
                doCollectDeleteAndInsert(sqlChannel, nowDevRow, lowerLogicPrimaryKeys)
                diffCollector?.recordInserted(nowDevRow, lowerLogicPrimaryKeys, table.lowerColumnNameLookupMap.keys)
                nowDevRow = devSortedDataIterator.nextRowOrNull()
            } else {
                // 需要对两条数据进行对比
                val cmp = cmpTableRowPrimaryKey(nowDevRow, nowTestRow, lowerLogicPrimaryKeys)
                if (cmp < 0) {
                    // nowDevRow 在测试库中不存在，需要插入
                    doCollectDeleteAndInsert(sqlChannel, nowDevRow, lowerLogicPrimaryKeys)
                    diffCollector?.recordInserted(nowDevRow, lowerLogicPrimaryKeys, table.lowerColumnNameLookupMap.keys)
                    nowDevRow = devSortedDataIterator.nextRowOrNull()
                } else if (cmp == 0) {
                    // 主键相等，需要比较数据是否相等
                    if (diffContext.compareFunction != null) {
                        val result = diffContext.compareFunction!!.invoke(nowDevRow, nowTestRow)
                        if (result) {
                            doCollectDeleteAndInsert(sqlChannel, nowDevRow, lowerLogicPrimaryKeys)
                            diffCollector?.recordModified(
                                nowDevRow, nowTestRow, emptyList(), lowerLogicPrimaryKeys, note = "customCompare"
                            )
                        }
                    } else {
                        val diffRow =
                            diffRow(nowDevRow, nowTestRow, table, lowerTableColumnCompareSet, lowerLogicPrimaryKeys)
                        if (diffRow != null) {
                            val changedColumns = lowerTableColumnCompareSet.filter {
                                !ValueEqualsHelper.canEquals(nowDevRow[it], nowTestRow[it])
                            }
                            diffCollector?.recordModified(
                                nowDevRow, nowTestRow, changedColumns, lowerLogicPrimaryKeys
                            )
                            when (updateStatementMode) {
                                UpdateStatementMode.INSERT -> doCollectDeleteAndInsert(
                                    sqlChannel,
                                    nowDevRow,
                                    lowerLogicPrimaryKeys
                                )

                                UpdateStatementMode.UPDATE_FULL -> sqlChannel.collect(
                                    SqlType.UPDATE_ALL,
                                    nowDevRow to lowerLogicPrimaryKeys
                                )

                                UpdateStatementMode.UPDATE -> sqlChannel.collect(
                                    SqlType.UPDATE_DIFF,
                                    diffRow to lowerLogicPrimaryKeys
                                )
                            }
                        }
                    }
                    nowDevRow = devSortedDataIterator.nextRowOrNull()
                    nowTestRow = testSortedDataIterator.nextRowOrNull()
                } else {
                    // nowTestRow 在开发库中不存在，需要删除
                    sqlChannel.collect(SqlType.DELETE, nowTestRow to lowerLogicPrimaryKeys)
                    diffCollector?.recordDeleted(nowTestRow, lowerLogicPrimaryKeys, table.lowerColumnNameLookupMap.keys)
                    nowTestRow = testSortedDataIterator.nextRowOrNull()
                }
            }
        }
    }

    if (sqlChannel is DefaultSqlChannel) {
        sqlChannel.callbackList.remove(callback)
    }
    callback.close()
    diffCollector?.finish(
        devRows = devCount,
        testRows = testCount,
        ignoredColumns = table.lowerColumnNameLookupMap.keys.subtract(lowerTableColumnCompareSet).sorted(),
    )
}

private fun doCollectDeleteAndInsert(sqlChannel: SqlChannel, row: TableRow, lowerLogicPrimaryKeys: Collection<String>) {
    sqlChannel.collect(SqlType.DELETE, row to lowerLogicPrimaryKeys)
    sqlChannel.collect(SqlType.INSERT, row)
}

private fun obtainLogicPrimaryKeys(table: Table, finalDiffContext: DiffContext): Collection<String> {
    // 从配置中获取主键
    val ruleList = finalDiffContext.tableRuleSupplier.supplyRules(PrimaryKeysRule::class)
    if (ruleList.isNotEmpty()) {
        return ruleList.first().lowercaseKeys
    }
    // 无规则情况下默认取真实主键
    return table.primaryKeys.map { it.lowercase() }
}

@Suppress("NOTHING_TO_INLINE")
private inline fun Iterator<TableRow>.nextRowOrNull(): TableRow? {
    return if (this.hasNext()) this.next() else null
}

private fun cmpTableRowPrimaryKey(
    devTableRow: TableRow,
    testTableRow: TableRow,
    lowerLogicPrimaryKeys: Collection<String>
): Int {
    lowerLogicPrimaryKeys.forEach {
        val cmp = ValueCmpHelper.canCompare(devTableRow[it], testTableRow[it])
        if (cmp != 0) {
            return cmp
        }
    }
    return 0
}

/**
 * 获取最终的更新语句处理策略
 */
private fun getFinalUpdateStatementMode(diffContext: DiffContext): UpdateStatementMode {
    val ruleList = diffContext.tableRuleSupplier.supplyRules(UpdateRule::class)
    if (ruleList.isNotEmpty()) {
        return ruleList.first().mode
    }
    return diffContext.defaultUpdateStatementMode
}


///**
// * 将数据按主键进行分组
// */
//private fun convertToRowMapByPrimaryKeys(
//    data: Collection<TableRow>,
//    logicPrimaryKeys: Collection<String>
//): MutableMap<String, TableRow> {
//    return data.associateBy { row ->
//        // 去计算获取分组key
//        val groupKey = logicPrimaryKeys.joinToString(Char.MAX_VALUE + "") {
//            row[it].toString()
//        }
//        row.mappingKey = groupKey
//        groupKey
//    }.toMutableMap()
//}

/**
 * 是否忽略行
 */
private fun isRowPassed(tableRow: TableRow, diffContext: DiffContext, passRuleList: List<PassRule>): Boolean {
    diffContext.passFilter?.let {
        return it.invoke(tableRow)
    }
    if (passRuleList.isEmpty()) {
        return false
    }
    passRuleList.forEach {
        if (tableRow.computeElResultAsTrue(it.condition)) {
            return true
        }
    }
    return false
}

private fun getTableLowerCompareColumnList(
    configFlyweight: ConfigFlyweight,
    diffContext: DiffContext,
    table: Table
): Set<String> {
    val ignoreRuleList = diffContext.tableRuleSupplier.supplyRules(IgnoreRule::class)
    val lowerIgnoreColumnSet = mutableSetOf<String>()
    ignoreRuleList.ifNotEmpty { ruleList ->
        ruleList.forEach { rule ->
            rule.lowercaseColumns.forEach {
                lowerIgnoreColumnSet.add(it)
            }
        }
    }
    lowerIgnoreColumnSet.addAll(configFlyweight.globalLowerIgnoreDiffColumns)
    return table.lowerColumnNameLookupMap.keys.subtract(lowerIgnoreColumnSet)
}

/**
 * 对比两条数据，返回差异值组成的行，如果返回null则表示两条数据完全一致
 */
private fun diffRow(
    devTableRow: TableRow,
    testTableRow: TableRow,
    devTable: Table,
    lowerTableColumnCompareSet: Set<String>,
    lowerLogicPrimaryKeys: Collection<String>
): TableRow? {
    val tableRow = TableRow(devTable, devTableRow)
    // 根据 要对比的字段 进行比对
    lowerTableColumnCompareSet.forEach { lowerColumn ->
        val devValue = devTableRow[lowerColumn]
        val testValue = testTableRow[lowerColumn]
        if (!ValueEqualsHelper.canEquals(devValue, testValue)) {
            tableRow[lowerColumn] = devValue
        }
    }
    // 差异数据为空，则两条数据一致
    if (tableRow.isEmpty()) {
        return null
    }

    // 补充主键数据
    lowerLogicPrimaryKeys.forEach {
        tableRow[it] = devTableRow[it]
    }
    return tableRow
}
