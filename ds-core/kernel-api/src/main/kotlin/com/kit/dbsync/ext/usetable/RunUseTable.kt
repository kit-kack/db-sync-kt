// Created by kitkack on 2025/7/27.
package com.kit.dbsync.ext.usetable

import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.action.DiffContext
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.config.rule.impl.GroupRule
import com.kit.dbsync.core.config.rule.supplier.TableRuleSupplier
import com.kit.dbsync.core.gen.data.loader.CollectionDataLoader
import com.kit.dbsync.core.gen.data.loader.EmptyDataLoader
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import kotlin.reflect.KClass


class RunUseTable : FuncContext() {
    internal val topMockTable = MockTable("<ROOT>", this)
    internal val tableOperationStack = ArrayDeque<BaseTableOperation>().also {
        it.add(topMockTable)
    }

    fun useTable(tableName: String): MockTable {
        return MockTable(tableName, runUseTable = this)
    }

    fun useQuery(tableName: String): QueryTable {
        return QueryTable(tableName, runUseTable = this)
    }
}

fun recursiveGenerateForBaseTableOperation(
    advancedAction: AdvancedAction,
    run: RunUseTable,
    env: Env,
    mode: GenerateMode
){
    advancedAction.recursiveGenerateForBaseTableOperation(run.topMockTable,env, mode)
}

private fun AdvancedAction.recursiveGenerateForBaseTableOperation(
    baseTableOperation: BaseTableOperation,
    env: Env,
    mode: GenerateMode
) {
    val data = baseTableOperation.children
    if (data.isEmpty()) {
        return
    }
    // 分组
    val mockTableList = mutableListOf<MockTable>()
    val queryTableList = mutableListOf<QueryTable>()
    data.forEach { item ->
        if (item is MockTable) {
            mockTableList.add(item)
        } else if (item is QueryTable) {
            queryTableList.add(item)
        }
    }

    if (mockTableList.isNotEmpty()) {
        this.recursiveGenerateForMockTableList(mockTableList, env, mode)
    }
    if (queryTableList.isNotEmpty()) {
        this.recursiveGenerateForQueryTableList(queryTableList, env, mode)
    }
}

private fun AdvancedAction.recursiveGenerateForMockTableList(
    mockTableList: List<MockTable>,
    env: Env,
    mode: GenerateMode
) {

    // 进行分组
    val group = mockTableList.groupBy {
        it.tableName
    }
    group.forEach {
        val tableName = it.key
        val table = this.configFlyweight.sqlTemplate.viewTable(env, tableName)
            ?: throw IllegalStateException(env.name + "环境不存在表${tableName}")
        // 判断是否存在lookupKeys
        val isExistAnyRelatedKey =
            it.value.any { mockTable -> mockTable.internalLookupKeys.isNotEmpty() || mockTable.internalGroupKeys.isNotEmpty() }
        val devTableDataList = if (isExistAnyRelatedKey) {
            this.configFlyweight.sqlTemplate.queryTableData(env, tableName)
        } else {
            emptyList()
        }

//        val matchedMap = mutableSetOf<TableRow>()
//        val toCompareList = mutableListOf<TableRow>()

        // 先进行分组
        val groupMap = it.value.groupBy { mockTable ->
            mockTable.internalGroupKeys
        }
        for ((groupData, mockTableList) in groupMap) {
            // 是否存在分组key
            val nonGroup = groupData.isEmpty()
            // 比较范围
            val oldDataScope = mutableSetOf<TableRow>()
            val newDataScope = mutableListOf<TableRow>()
            // 搜索的数据范围
            val searchScope: List<TableRow> = if (nonGroup) {
                devTableDataList
            } else {
                devTableDataList.filter { devData ->
                    groupData.all { entry ->
                        devData[entry.key] == entry.value
                    }
                }.apply {
                    // 添加到比较范围中
                    oldDataScope.addAll(this)
                }
//                // 添加到匹配组中
//                matchedMap.addAll(list)
//                list
            }

            for (mockTable in mockTableList) {
                // 匹配一行数据
                val matchedRow = matchRowByLookupKeys(mockTable, searchScope)
                if (nonGroup && matchedRow != null) {
                    // 无分组的情况，将匹配到的数据添加到匹配组中
                    oldDataScope.add(matchedRow)
                }

                val finalRow = convertMockTableToTableRow(mockTable, matchedRow, table)

                // 初始化子节点
                mockTable.internalInitializer?.let { initializer ->
                    initializer.accept(finalRow)
                    // 递归处理
                    this.recursiveGenerateForBaseTableOperation(mockTable, env, mode)
                }
                newDataScope.add(finalRow)
            }

            // 对比
            val finalOldDataScope = if (mode == GenerateMode.FULL) {
                emptyList()
            } else {
                oldDataScope
            }
            val diffContext = DiffContext().apply {
                this.tableRuleSupplier = UseTableRuleSupplier(tableName, groupData.keys)
            }
            this.manualDiffDataOverride(
                table,
                CollectionDataLoader(newDataScope),
                CollectionDataLoader(finalOldDataScope),
                diffContext)
        }

    }
}

private class UseTableRuleSupplier(private val tableName: String, private val groupKeys: Set<String>) :
    TableRuleSupplier {
    @Suppress("UNCHECKED_CAST")
    override fun <R : Rule> supplyRules(ruleClass: KClass<R>): List<R> {
        if (ruleClass == GroupRule::class && groupKeys.isNotEmpty()) {
            return listOf(GroupRule(tableName.lowercase(), groupKeys)) as List<R>
        }
        return emptyList()
    }
}


private fun AdvancedAction.recursiveGenerateForQueryTableList(
    queryList: List<QueryTable>,
    env: Env,
    mode: GenerateMode
) {
    // 进行分组
    val group = queryList.groupBy {
        it.tableName
    }
    val sqlTemplate = this.configFlyweight.sqlTemplate
    group.forEach {
        val tableName = it.key
        val table = this.configFlyweight.sqlTemplate.viewTable(env, tableName)
            ?: throw IllegalStateException(env.name + "环境不存在表${tableName}")


        // 先进行分组
        val groupMap = it.value.groupBy { mockTable ->
            mockTable.internalGroupKeys
        }
        for ((groupData, queryTableList) in groupMap) {
            val newDataScope = mutableListOf<TableRow>()
            for (queryTable in queryTableList) {
                // 查询数据
                val devTableDataList = queryData(sqlTemplate, env, queryTable)
                queryTable.internalInitializer?.let { initializer ->
                    devTableDataList.forEach { devData ->
                        initializer.accept(devData)
                        // 递归处理
                        this.recursiveGenerateForBaseTableOperation(queryTable, env, mode)
                    }
                }
                newDataScope.addAll(devTableDataList)
            }

            val diffContext = DiffContext().apply {
                this.tableRuleSupplier = UseTableRuleSupplier(tableName, groupData.keys)
            }
            this.manualDiffDataOverride(
                table,
                CollectionDataLoader(newDataScope),
                EmptyDataLoader,
                diffContext)

        }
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


private fun queryData(sqlTemplate: SqlTemplate, env: Env, baseTableOperation: BaseTableOperation): List<TableRow> {
    val sb = StringBuilder("select * from [[${baseTableOperation.tableName}]] where 1 = 1 ")
    baseTableOperation.internalGroupKeys.forEach { (key, _) ->
        sb.append(" and $key = :$key")
    }
    baseTableOperation.internalLookupKeys.forEach { (key, _) ->
        sb.append(" and $key = :$key")
    }
    val params = mutableMapOf<String, Any?>()
    params.putAll(baseTableOperation.internalGroupKeys)
    params.putAll(baseTableOperation.internalLookupKeys)
    return sqlTemplate.querySqlWithTable(env, baseTableOperation.tableName, sb.toString(), params)
}