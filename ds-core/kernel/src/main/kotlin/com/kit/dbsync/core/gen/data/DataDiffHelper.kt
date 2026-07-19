// Created by kitkack on 2026/7/5.
package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.rule.impl.IgnoreRule
import com.kit.dbsync.core.config.rule.impl.PassRule
import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.SqlContext
import com.kit.dbsync.core.utils.SqlOperation
import com.kit.dbsync.core.utils.ValueEqualsHelper
import com.kit.dbsync.core.utils.ifNotEmpty
import com.kit.dbsync.core.utils.resolveContextFromOperation
import org.springframework.util.Assert
import java.util.concurrent.CompletableFuture


class DataDiffHelper(
    private val configFlyweight: ConfigFlyweight,
    private val table: Table,
    private val diffContext: DiffContext
) {
    private val tableName = table.tableName
    private val sqlTemplate = configFlyweight.sqlTemplate
    private val chain = Chain(tableName)

    private lateinit var devRowMap: MutableMap<String, TableRow>
    private lateinit var testRowMap: MutableMap<String, TableRow>
    private lateinit var lowerLogicPrimaryKeys: List<String>

    val toInsertMap = mutableMapOf<String, TableRow>()
    val toUpdateList = mutableListOf<TableRow>()

    fun diff() {
        this.ensurePrimaryKeys()
        this.ensureDataLoad()

        // 比较前准备
        val passRuleList = diffContext.tableRuleSupplier.supplyRules(PassRule::class)
        val lowerTableColumnCompareSet = this.getTableLowerCompareColumnList(configFlyweight, diffContext, table)
        // 开始diff
        devRowMap.forEach { (lookupKey, devRow) ->
            val testRow = testRowMap.remove(lookupKey)
            // 判断是否忽略跳过比较一行数据
            if (!isRowPassed(devRow, passRuleList)) {
                if (testRow == null) {
                    // 测试环境没有这条数据，需要插入
                    toInsertMap[lookupKey] = devRow
                } else {
                    if (diffContext.compareFunction != null) {
                        val result = diffContext.compareFunction!!.invoke(devRow, testRow)
                        if (result) {
                            toInsertMap[lookupKey] = devRow
                        }
                    } else {
                        // 需要对两条数据进行对比
                        val diffRow = diffRow(devRow, testRow, lowerTableColumnCompareSet)
                        if (diffRow != null) {
                            if (diffContext.isConvertToInsertForUpdateSt) {
                                toInsertMap[lookupKey] = devRow
                            } else {
                                toUpdateList.add(diffRow)
                            }
                        }
                    }

                }
            }
        }

    }

    /**
     * 对比两条数据，返回差异值组成的行，如果返回null则表示两条数据完全一致
     */
    private fun diffRow(
        devTableRow: TableRow, testTableRow: TableRow, lowerTableColumnCompareSet: Set<String>
    ): TableRow? {
        val tableRow = TableRow(table, devTableRow)
        // 根据 要对比的字段 进行比对
        lowerTableColumnCompareSet.forEach { lowerColumn ->
            val devValue = devTableRow.getValue(lowerColumn)
            val testValue = testTableRow.getValue(lowerColumn)
            if (!ValueEqualsHelper.canEquals(devValue, testValue)) {
                tableRow[lowerColumn] = devValue
            }
        }
        // 差异数据为空，则两条数据一致
        if (tableRow.isEmpty()) {
            return null
        }

        // 补充主键数据
        table.lowerLogicPrimaryKeys.forEach {
            tableRow[it] = devTableRow.getValue(it)
        }
        return tableRow
    }


    /**
     * 是否忽略行
     */
    private fun isRowPassed(tableRow: TableRow, passRuleList: List<PassRule>): Boolean {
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

    private fun ensurePrimaryKeys() {
        val logicPrimaryKeys = if (diffContext.primaryKeys.isNullOrEmpty()) {
            table.primaryKeys.map { it.lowercase() }
        } else {
            diffContext.primaryKeys!!.map { it.lowercase() }
        }
        Assert.notEmpty(
            logicPrimaryKeys,
            "表${table.tableName}没有配置主键，无法进行数据对比（推荐使用全覆盖方式更新数据，或者在配置文件指定主键）"
        )
        this.lowerLogicPrimaryKeys = logicPrimaryKeys
    }


    private fun ensureDataLoad() {
        val devDataFuture = this.queryData(Env.DEV)
        val testDataFuture = this.queryData(Env.TEST)
        CompletableFuture.allOf(devDataFuture, testDataFuture).join()
        this.devRowMap = devDataFuture.get()
        this.testRowMap = testDataFuture.get()
    }


    private fun queryData(env: Env): CompletableFuture<MutableMap<String, TableRow>> {
        val context = resolveQueryContext(env)
        return if (context == null) {
            CompletableFuture.completedFuture(mutableMapOf())
        } else {
            CompletableFuture.supplyAsync {
                val list = sqlTemplate.querySqlWithTable(env, tableName, context)
                convertToRowMapByPrimaryKeys(list, this.lowerLogicPrimaryKeys)
            }
        }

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

    private fun resolveQueryContext(env: Env): SqlContext? {
        val builder = diffContext.queryBuilder ?: return null
        val operation = builder(SqlOperation(), env)
        return resolveContextFromOperation(operation)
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
        lowerIgnoreColumnSet.addAll(configFlyweight.lowerIgnoreDiffColumns)
        return table.lowerColumnNameLookupMap.keys.subtract(lowerIgnoreColumnSet)
    }
}