package com.kit.dbsync.core.gen.core

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.impl.FilterRule
import com.kit.dbsync.core.config.rule.impl.support.RULE_CONTEXT_LOWER_DEPEND_TABLE_GRAPH
import com.kit.dbsync.core.config.rule.impl.support.RULE_CONTEXT_SUPPORT_FILTER_TABLE_SET
import com.kit.dbsync.core.config.rule.impl.support.TableLink
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.event.SqlGenEvent
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlResult
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.StatementType
import com.kit.dbsync.core.result.builder.SqlBuilderCallback
import org.jgrapht.Graph


private typealias TableRowSqlGenList = MutableList<Pair<SqlType<*>, Collection<TableRow>>>

/**
 * 表节点处理状态
 */
private data class TableNodeStatus(
    /**
     * null -> 不支持处理 false-> 支持但未处理 true-> 已处理
     */
    var filterProcessed: Boolean? = null,
    var filterChangeList: List<TableRow> = mutableListOf(),
    var toDealDataList: List<Pair<SqlType<*>, Collection<TableRow>>>? = null,
)

internal class SqlResultOutputHelper(private val configFlyweight: ConfigFlyweight) {

    private val ruleResolver = configFlyweight.ruleResolver
    private val callbackMap = mutableMapOf<String, SqlBuilderCallback>()

    /**
     * 节点状态map
     */
    private val lowerTableNodeStatusMap: Map<String, TableNodeStatus> by lazy {
        val supportFilterTableSet = ruleResolver.context.attrs[RULE_CONTEXT_SUPPORT_FILTER_TABLE_SET]
        if (supportFilterTableSet.isNullOrEmpty()) {
            emptyMap()
        } else {
            // 初始化表节点处理状态为false
            supportFilterTableSet.associate { tableName ->
                tableName.lowercase() to TableNodeStatus(filterProcessed = false)
            }
        }
    }

    private val isIncludeSchema = GenerateProperty.INCLUDE_SCHEMA.readBoolValue(configFlyweight.genConfig)

    /**
     * 这里使用测试环境的生成语法
     */
    private fun createSqlGenerator(lowercaseTableName: String): SqlGenerator {
        val holder = configFlyweight.datasourceHolder.test
        return SqlGenerator(
            table = configFlyweight.sqlTemplate.viewDevTable(lowercaseTableName),
            dialectInstance = holder.metadataQuery.currentDialectInstance,
            style = holder.style,
            transformIfIsKeyword = holder.transformIfIsKeyword,
            isIncludeSchema,
            sqlOutputStyle = configFlyweight.sqlOutputStyle
        )
    }


    /**
     * 处理输出SQL语句，若存在过滤场景需暂存后置处理
     */
    internal fun deal(
        lowercaseTableName: String,
        dataList: MutableList<Pair<SqlType<*>, Any?>>,
        callback: SqlBuilderCallback?
    ) {
        if (callback == null) {
            callbackMap.remove(lowercaseTableName)
        } else {
            callbackMap[lowercaseTableName] = callback
        }
        // 过滤处理，仅处理DML中Collection<Row>类型的数据
        val sqlGenerator = createSqlGenerator(lowercaseTableName)
        val sqlResultList = mutableListOf<SqlResult>()

        @Suppress("UNCHECKED_CAST")
        var toDealDataList = dataList.filter { (sqlType, data) ->
            val toDeal = sqlType.statementType == StatementType.DML && data is Collection<*>
            if (!toDeal) {
                sqlGenerator.unsafeGenSql(sqlType, data, callback)
                    .ifValid {
                        sqlResultList.add(it)
                        configFlyweight.triggerEvent(SqlGenEvent(lowercaseTableName, it))
                    }
            }
            toDeal
        } as TableRowSqlGenList
        // 如果为空，也会跳过
        var directDeal = toDealDataList.isNotEmpty()
        // 获取tableNodeStatus
        val nodeStatus = lowerTableNodeStatusMap[lowercaseTableName]
        if (nodeStatus != null) {
            if (!directDeal) {
                // 差异数据为空，也可直接跳过
                nodeStatus.filterProcessed = true
            } else {
                // 依赖表未处理，则先暂存起来，待后续处理
                if (ruleResolver.context.ensureDependTableIsProcessed(lowercaseTableName) == false) {
                    nodeStatus.toDealDataList = toDealDataList
                    val logInfo = "暂存表[${lowercaseTableName}]数据，待后续过滤处理"
                    configFlyweight.triggerEvent(LogEvent(logInfo))
                    directDeal = false
                }

                if (directDeal) {
                    // 可以处理当前过滤数据
                    toDealDataList = this.filterDealData(lowercaseTableName, toDealDataList, nodeStatus)
                }
            }
        }
        if (directDeal) {
            // 直接处理
            toDealDataList.forEach { (sqlType, data) ->
                sqlGenerator.unsafeGenSql(sqlType, data, callback)
                    .ifValid {
                        sqlResultList.add(it)
                        configFlyweight.triggerEvent(SqlGenEvent(lowercaseTableName, it))
                    }
            }
        }
        this.writeSqlResult(lowercaseTableName, sqlResultList)
    }

    /**
     * 写入SQL结果
     */
    private fun writeSqlResult(lowercaseTableName: String, sqlResultList: List<SqlResult>) {
        configFlyweight.sqlStorageDeque.forEach {
            it.writeSqlResult(lowercaseTableName, sqlResultList)
        }
    }


    /**
     * 最终输出过滤场景下的数据
     */
    internal fun finalOutputFilter() {
        val graph = ruleResolver.context.attrs[RULE_CONTEXT_LOWER_DEPEND_TABLE_GRAPH] ?: return

        lowerTableNodeStatusMap.entries.filter {
            it.value.filterProcessed == false
        }.forEach { (lowercaseTableName, tableNodeStatus) ->
            this.doFinalFilterData(lowercaseTableName, tableNodeStatus, graph, lowerTableNodeStatusMap)
        }

        // 最终输出过滤数据
        var alreadyOutputFirstRemark = false
        val sqlStorage = configFlyweight.sqlStorageDeque.first()
        lowerTableNodeStatusMap.entries.filter {
            it.value.filterProcessed == true
        }.forEach { (lowercaseTableName, tableNodeStatus) ->
            if (!tableNodeStatus.toDealDataList.isNullOrEmpty()) {
                val sqlGenerator = createSqlGenerator(lowercaseTableName)
                var hasDml = false
                val list = tableNodeStatus.toDealDataList!!.mapNotNull { (sqlType, data) ->
                    if (sqlType.statementType == StatementType.DML) {
                        hasDml = true
                    }
                    sqlGenerator.unsafeGenSql(sqlType, data, callbackMap[lowercaseTableName]).orElse(null).also {
                        if (it != null) {
                            configFlyweight.triggerEvent(SqlGenEvent(lowercaseTableName, it))
                        }
                    }
                }
                if (hasDml && !alreadyOutputFirstRemark) {
                    alreadyOutputFirstRemark = true
                    val onceFrontRemark = "\n\n------------------------ 过滤后文本 ------------------------\n\n\n"
                    sqlStorage.writeRaw(onceFrontRemark, statementType = StatementType.DML)
                }
                this.writeSqlResult(lowercaseTableName, list)
            }
        }
    }


    /**
     * 最终处理过滤场景时，先根据依赖图查找[lowercaseTableName]依赖的表是否已处理，若未处理则暂存起来待后续处理
     * 若依赖表都已处理或无法处理，则直接处理当前[lowercaseTableName]的数据。
     *
     * 若当前表数据满足任一条件：
     *  - 存在过滤规则，且匹配
     *  - 关联值出现在 依赖表的过滤数据中
     *
     * 则当前表数据也会被标识为过滤数据，收集起来后续统一处理，
     * 否则则直接生成处理
     */
    private fun filterDealData(
        lowercaseTableName: String,
        dataList: TableRowSqlGenList,
        tableNodeStatus: TableNodeStatus
    ): TableRowSqlGenList {
        val filterRules = ruleResolver.getMatchRules(lowercaseTableName, FilterRule::class)

        // 获取所有的入度边
        val dependGraph = ruleResolver.context.attrs[RULE_CONTEXT_LOWER_DEPEND_TABLE_GRAPH]
        val outgoingEdges = if (dependGraph?.containsVertex(lowercaseTableName) == true) {
            dependGraph.outgoingEdgesOf(lowercaseTableName) ?: emptyList()
        } else {
            emptyList<TableLink>()
        }
        val toFilterDataList = mutableListOf<Pair<SqlType<*>, Collection<TableRow>>>()
        val toDirectDealList = mutableListOf<Pair<SqlType<*>, Collection<TableRow>>>()

        dataList.forEach { (sqlType, data) ->
            val (toFilter, toDeal) = data.partition { row ->
                // 条件1：存在过滤规则，且匹配
                val any = filterRules.any { rule ->
                    row.computeElResultAsTrue(rule.condition)
                }
                if (any) {
                    return@partition true
                }
                // 条件2: 关联值出现在 依赖表的过滤数据中
                // 从 outgoing中找是否有匹配
                outgoingEdges.any { edge ->
                    val targetTableName = dependGraph!!.getEdgeTarget(edge)
                    isRowMatchChange(row, edge, lowerTableNodeStatusMap[targetTableName])
                }
            }
            toFilterDataList.add(sqlType to toFilter)
            toDirectDealList.add(sqlType to toDeal)
        }
        tableNodeStatus.filterProcessed = true
        tableNodeStatus.toDealDataList = toFilterDataList

        return toDirectDealList
    }


    /**
     * 最终处理过滤场景时，先根据[graph]查找[lowercaseTableName]依赖的表是否已处理，若未处理则递归处理依赖表
     * 若依赖表都已处理或无法处理，则直接处理当前[lowercaseTableName]的数据。
     *
     * 若当前表数据满足任一条件：
     *  - 存在过滤规则，且匹配
     *  - 关联值出现在 依赖表的过滤数据中
     *
     * 则当前表数据也会被标识为过滤数据，收集起来后续统一处理，
     * 否则则直接生成处理
     */
    private fun doFinalFilterData(
        lowercaseTableName: String,
        tableNodeStatus: TableNodeStatus,
        graph: Graph<String, TableLink>,
        tableNodeStatusMap: Map<String, TableNodeStatus>
    ) {
        val filterRules = ruleResolver.getMatchRules(lowercaseTableName, FilterRule::class)
        // 因为会递归处理，所以这里需要判断是否已处理
        if (tableNodeStatus.filterProcessed != false) {
            return
        }
        if (tableNodeStatus.toDealDataList.isNullOrEmpty()) {
            tableNodeStatus.filterProcessed = true
            return
        }

        val outgoingEdges = graph.outgoingEdgesOf(lowercaseTableName) ?: emptyList()

        val toFilterDataList = mutableListOf<Pair<SqlType<*>, Collection<TableRow>>>()
        val toDirectDealList = mutableListOf<Pair<SqlType<*>, Collection<TableRow>>>()

        tableNodeStatus.toDealDataList!!.forEach { (sqlType, data) ->
            val (toFilter, toDeal) = data.partition { row ->
                // 条件1：存在过滤规则，且匹配
                val any = filterRules.any { rule ->
                    row.computeElResultAsTrue(rule.condition)
                }
                if (any) {
                    return@partition true
                }
                // 条件2: 关联值出现在 依赖表的过滤数据中
                // 从 outgoing中找是否有匹配
                outgoingEdges.any { edge ->
                    val target = graph.getEdgeTarget(edge)
                    val targetTableNodeStatus = tableNodeStatusMap[target]
                    // 若依赖表尚未处理，则递归处理依赖表
                    if (targetTableNodeStatus?.filterProcessed == false) {
                        doFinalFilterData(target, targetTableNodeStatus, graph, tableNodeStatusMap)
                    }
                    isRowMatchChange(row, edge, targetTableNodeStatus)
                }
            }
            toFilterDataList.add(sqlType to toFilter)
            toDirectDealList.add(sqlType to toDeal)
        }
        tableNodeStatus.filterProcessed = true
        tableNodeStatus.toDealDataList = toFilterDataList


        // 直接输出
        if (toFilterDataList.isNotEmpty()) {
            val sqlGenerator = createSqlGenerator(lowercaseTableName)
            this.writeSqlResult(lowercaseTableName, toDirectDealList.mapNotNull { (sqlType, data) ->
                sqlGenerator.unsafeGenSql(sqlType, data, callbackMap[lowercaseTableName]).orElse(null).also {
                    if (it != null) {
                        configFlyweight.triggerEvent(SqlGenEvent(lowercaseTableName, it))
                    }
                }
            })
        }
    }


    /**
     * 确保依赖的表已处理
     */
    private fun RuleContext.ensureDependTableIsProcessed(lowercaseTableName: String): Boolean? {
        val dependencyGraph = this.attrs[RULE_CONTEXT_LOWER_DEPEND_TABLE_GRAPH] ?: return null
        if (!dependencyGraph.containsVertex(lowercaseTableName)) {
            return null
        }
        val outgoingEdges = dependencyGraph.outgoingEdgesOf(lowercaseTableName)
        if (outgoingEdges.isNullOrEmpty()) {
            return null
        }

        val allProcessed = outgoingEdges.all {
            val target = dependencyGraph.getEdgeTarget(it)
            val targetStatus = lowerTableNodeStatusMap[target]
            targetStatus?.filterProcessed != false
        }
        return allProcessed
    }

}

/**
 * 判断当前行数据关联值 是否出现在 依赖表的 过滤数据中
 */
private fun isRowMatchChange(
    tableRow: TableRow,
    tableLink: TableLink,
    targetTableNodeStatus: TableNodeStatus?
): Boolean {
    val targetToDealTableList = targetTableNodeStatus?.toDealDataList
    if (targetToDealTableList.isNullOrEmpty()) {
        return false
    }

    // 遍历所有关联条件
    for (whereMap in tableLink.whereList) {
        // 如果关联条件只有自身属性条件，无关联他表字段条件，则不匹配
        var hasRelationTargetTable = false
        val match = whereMap.all { (column, rela) ->
            val relaColumn = rela.lowerLinkColumn != null
            if (!hasRelationTargetTable) {
                hasRelationTargetTable = relaColumn
            }
            val rowValue = tableRow[column]?.toString()
            if (relaColumn) {
                // 去依赖表的过滤数据中寻找对应关联字段的值是否匹配
                targetToDealTableList.any { (_, targetRows) ->
                    targetRows.any { targetRow ->
                        (targetRow.sourceTableRow ?: targetRow)[rela.lowerLinkColumn]?.toString() == rowValue
                    }
                }
            } else {
                // 直接对比值
                rowValue == rela.linkValue
            }
        }

        if (match && hasRelationTargetTable) {
            return true
        }
    }
    return false
}