// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.gen.data
//
//import com.kit.dbsync.core.action.DiffContext
//import com.kit.dbsync.core.config.ConfigFlyweight
//import com.kit.dbsync.core.config.Env
//import com.kit.dbsync.core.config.rule.impl.*
//import com.kit.dbsync.core.gen.core.Chain
//import com.kit.dbsync.core.model.Table
//import com.kit.dbsync.core.model.TableRow
//import com.kit.dbsync.core.result.SqlType
//import com.kit.dbsync.core.utils.ValueEqualsHelper
//import com.kit.dbsync.core.utils.ifNotEmpty
//import org.springframework.util.Assert
//
///**
// * 内部全量覆盖
// */
//internal fun internalFullDataOverride(
//    configFlyweight: ConfigFlyweight,
//    tableName: String,
//    diffContext: DiffContext
//): Chain {
//    val sqlTemplate = configFlyweight.sqlTemplate
//    val chain = Chain(tableName)
//    // 2-1.先清空表数据
//    chain.collect(SqlType.TRUNCATE)
//    // 2-2.过滤跳过行后插入所有数据
//    val passRuleList = diffContext.tableRuleSupplier.supplyRules(PassRule::class)
//    val devData = sqlTemplate.queryTableData(Env.DEV, tableName).filter {
//        !isRowPassed(it, diffContext, passRuleList)
//    }
////    chain.collect(SqlType.BATCH_INSERT_WITHOUT_DELETE, devData)
//    return chain
//}
//
//
///**
// * 内部数据diff实现
// */
//internal fun internalManualDiffDataOverride(
//    configFlyweight: ConfigFlyweight,
//    table: Table,
//    devData: Collection<TableRow>,
//    testData: Collection<TableRow>,
//    diffContext: DiffContext
//): Chain {
//
//    // init table logic primary keys
//    val lowerLogicPrimaryKeys = obtainLogicPrimaryKeys(table, diffContext)
//    Assert.notEmpty(
//        lowerLogicPrimaryKeys,
//        "表${table.tableName}没有配置主键，无法进行数据对比（推荐使用全覆盖方式更新数据，或者在配置文件指定主键）"
//    )
//
//    // 生成sql工具
//    val chain = Chain(table.tableName)
//    // 数据分组
//    val devRowMap = convertToRowMapByPrimaryKeys(devData, lowerLogicPrimaryKeys)
//    val testRowMap = convertToRowMapByPrimaryKeys(testData, lowerLogicPrimaryKeys)
//
//    val toInsertMap = mutableMapOf<String, TableRow>()
//    val toUpdateList = mutableListOf<TableRow>()
//
//
//    val passRuleList = diffContext.tableRuleSupplier.supplyRules(PassRule::class)
//    val lowerTableColumnCompareSet = getTableLowerCompareColumnList(configFlyweight, diffContext, table)
//    val updateStatementMode = getFinalUpdateStatementMode(diffContext)
//
//    // 开始diff
//    devRowMap.forEach { (lookupKey, devRow) ->
//        val testRow = testRowMap.remove(lookupKey)
//        // 判断是否忽略跳过比较一行数据
//        if (!isRowPassed(devRow, diffContext, passRuleList)) {
//            if (testRow == null) {
//                // 测试环境没有这条数据，需要插入
//                toInsertMap[lookupKey] = devRow
//            } else {
//                // 需要对两条数据进行对比
//                if (diffContext.compareFunction != null) {
//                    val result = diffContext.compareFunction!!.invoke(devRow, testRow)
//                    if (result) {
//                        toInsertMap[lookupKey] = devRow
//                    }
//                } else {
//                    val diffRow = diffRow(devRow, testRow, table, lowerTableColumnCompareSet, lowerLogicPrimaryKeys)
//                    if (diffRow != null) {
//                        when (updateStatementMode) {
//                            UpdateStatementMode.INSERT -> toInsertMap[lookupKey] = devRow
//                            UpdateStatementMode.UPDATE_FULL -> toUpdateList.add(devRow)
//                            UpdateStatementMode.UPDATE -> toUpdateList.add(diffRow)
//                        }
//                    }
//                }
//            }
//        }
//    }
//
//    // testMap剩余的数据都将是需要删除的数据
//    val toDeleteList = testRowMap.values.filter {
//        !isRowPassed(it, diffContext, passRuleList)
//    }.toMutableList()
//    // 处理分组数据
//    handleGroupDataOverride(diffContext, toInsertMap, toDeleteList, toUpdateList, table, devRowMap, chain)
//
////    // 1.delete
////    toDeleteList.ifNotEmpty {
////        chain.collect(SqlType.BATCH_DELETE, it to lowerLogicPrimaryKeys)
////    }
////
////    // 2.update
////    toUpdateList.ifNotEmpty {
////        val updateSqlType = if (updateStatementMode == UpdateStatementMode.UPDATE_FULL) {
////            SqlType.BATCH_UPDATE_ALL
////        } else {
////            SqlType.BATCH_UPDATE_DIFF
////        }
////        chain.collect(updateSqlType, it to lowerLogicPrimaryKeys)
////    }
////    // 3.insert
////    toInsertMap.values.ifNotEmpty {
////        chain.collect(SqlType.BATCH_INSERT, it to lowerLogicPrimaryKeys)
////    }
//    return chain
//}
//
//private fun obtainLogicPrimaryKeys(table: Table, finalDiffContext: DiffContext): Collection<String> {
//    // 从配置中获取主键
//    val ruleList = finalDiffContext.tableRuleSupplier.supplyRules(PrimaryKeysRule::class)
//    if (ruleList.isNotEmpty()) {
//        return ruleList.first().lowercaseKeys
//    }
//    // 无规则情况下默认取真实主键
//    return table.primaryKeys.map { it.lowercase() }
//}
//
///**
// * 获取最终的更新语句处理策略
// */
//private fun getFinalUpdateStatementMode(diffContext: DiffContext): UpdateStatementMode {
//    val ruleList = diffContext.tableRuleSupplier.supplyRules(UpdateRule::class)
//    if (ruleList.isNotEmpty()) {
//        return ruleList.first().mode
//    }
//    return diffContext.defaultUpdateStatementMode
//}
//
//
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
//
///**
// * 是否忽略行
// */
//private fun isRowPassed(tableRow: TableRow, diffContext: DiffContext, passRuleList: List<PassRule>): Boolean {
//    diffContext.passFilter?.let {
//        return it.invoke(tableRow)
//    }
//    if (passRuleList.isEmpty()) {
//        return false
//    }
//    passRuleList.forEach {
//        if (tableRow.computeElResultAsTrue(it.condition)) {
//            return true
//        }
//    }
//    return false
//}
//
//private fun getTableLowerCompareColumnList(
//    configFlyweight: ConfigFlyweight,
//    diffContext: DiffContext,
//    table: Table
//): Set<String> {
//    val ignoreRuleList = diffContext.tableRuleSupplier.supplyRules(IgnoreRule::class)
//    val lowerIgnoreColumnSet = mutableSetOf<String>()
//    ignoreRuleList.ifNotEmpty { ruleList ->
//        ruleList.forEach { rule ->
//            rule.lowercaseColumns.forEach {
//                lowerIgnoreColumnSet.add(it)
//            }
//        }
//    }
//    lowerIgnoreColumnSet.addAll(configFlyweight.globalLowerIgnoreDiffColumns)
//    return table.lowerColumnNameLookupMap.keys.subtract(lowerIgnoreColumnSet)
//}
//
///**
// * 对比两条数据，返回差异值组成的行，如果返回null则表示两条数据完全一致
// */
//private fun diffRow(
//    devTableRow: TableRow,
//    testTableRow: TableRow,
//    devTable: Table,
//    lowerTableColumnCompareSet: Set<String>,
//    lowerLogicPrimaryKeys: Collection<String>
//): TableRow? {
//    val tableRow = TableRow(devTable, devTableRow)
//    // 根据 要对比的字段 进行比对
//    lowerTableColumnCompareSet.forEach { lowerColumn ->
//        val devValue = devTableRow[lowerColumn]
//        val testValue = testTableRow[lowerColumn]
//        if (!ValueEqualsHelper.canEquals(devValue, testValue)) {
//            tableRow[lowerColumn] = devValue
//        }
//    }
//    // 差异数据为空，则两条数据一致
//    if (tableRow.isEmpty()) {
//        return null
//    }
//
//    // 补充主键数据
//    lowerLogicPrimaryKeys.forEach {
//        tableRow[it] = devTableRow[it]
//    }
//    return tableRow
//}