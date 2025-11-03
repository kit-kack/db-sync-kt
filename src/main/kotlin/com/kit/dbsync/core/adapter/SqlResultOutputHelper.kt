package com.kit.dbsync.core.adapter

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.LookupKey
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.impl.FilterRule
import com.kit.dbsync.core.config.rule.impl.support.RULE_CONTEXT_DEPEND_TABLE_GRAPH
import com.kit.dbsync.core.config.rule.impl.support.RULE_CONTEXT_TABLE_NODE_STATUS
import com.kit.dbsync.core.config.rule.impl.support.TableLink
import com.kit.dbsync.core.config.rule.impl.support.TableNodeStatus
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.event.SqlGenEvent
import com.kit.dbsync.core.gen.result.SqlResult
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.StatementType
import com.kit.dbsync.core.gen.result.getSqlGenerator
import com.kit.dbsync.core.model.Row
import org.jgrapht.Graph


private typealias TableRowSqlGenList = MutableList<Pair<SqlType<*>, Collection<Row>>>

class SqlResultOutputHelper(private val configFlyweight: ConfigFlyweight) {

    val tableNodeStatus get() = configFlyweight.ruleResolver.context.attrs.get(RULE_CONTEXT_TABLE_NODE_STATUS)

    /**
     * 处理输出SQL语句，若存在过滤场景需暂存后置处理
     */
    internal fun deal(tableName: String,dataList: MutableList<Pair<SqlType<*>, Any?>>) {
        // 过滤处理，仅处理DML中Collection<Row>类型的数据
        val sqlGenerator = configFlyweight.getSqlGenerator(tableName)
        val sqlResultList = mutableListOf<SqlResult>()
        @Suppress("UNCHECKED_CAST")
        var toDealDataList = dataList.filter { (sqlType, data) ->
            val toDeal = sqlType.statementType === StatementType.DML && data is Collection<*>
            if(!toDeal){
                sqlGenerator.unsafeGenSql(sqlType, data)
                    .ifPresent(sqlResultList::add)
            }
            toDeal
        } as TableRowSqlGenList
        // 如果为空，也会跳过
        var directDeal = toDealDataList.isNotEmpty()
        // 获取tableNodeStatus
        val nodeStatus = tableNodeStatus?.get(tableName)
        if(nodeStatus != null){
            if(!directDeal){
                // 差异数据为空，也可直接跳过
                nodeStatus.filterProcessed = true
            }else{
                // 依赖表未处理，则先暂存起来，待后续处理
                if(configFlyweight.ruleResolver.context.ensureDependTableIsProcessed(tableName) == false){
                    nodeStatus.toDealDataList = toDealDataList
                    val logInfo = "暂存表[${tableName}]数据，待后续过滤处理"
                    configFlyweight.triggerEvent(LogEvent(logInfo))
                    directDeal = false
                }

                if(directDeal){
                    // 可以处理当前过滤数据
                    toDealDataList = configFlyweight.filterDealData(tableName,toDealDataList,nodeStatus)
                }
            }
        }
        if(directDeal){
            // 直接处理
            toDealDataList.forEach { (sqlType, data) ->
                sqlGenerator.unsafeGenSql(sqlType, data)
                    .ifPresent(sqlResultList::add)
            }
        }
        if(sqlResultList.isNotEmpty()){
            configFlyweight.triggerEvent(SqlGenEvent(tableName, sqlResultList))
        }
        configFlyweight.fileWriter.write(tableName, sqlResultList)
    }


    /**
     * 最终输出过滤场景下的数据
     */
    internal fun finalOutputFilter(){
        val graph = configFlyweight.ruleResolver.context.attrs.get(RULE_CONTEXT_DEPEND_TABLE_GRAPH) ?: return
        val tableNodeStatusMap = configFlyweight.ruleResolver.context.attrs.get(RULE_CONTEXT_TABLE_NODE_STATUS) ?: return

        tableNodeStatusMap.entries.filter {
                it.value.filterProcessed == false
        }.forEach { (tableName, tableNodeStatus) ->
            configFlyweight.doFinalFilterData(tableName,tableNodeStatus,graph,tableNodeStatusMap)
        }

        // 最终输出过滤数据
        val onceFrontRemark = OnceFrontRemark("\n\n------------------------ 过滤后文本 ------------------------\n\n\n")
        tableNodeStatusMap.entries.filter {
                it.value.filterProcessed == true
        }.forEach { (tableName, tableNodeStatus) ->
            if(!tableNodeStatus.toDealDataList.isNullOrEmpty()){
                val sqlGenerator = configFlyweight.getSqlGenerator(tableName)
                val list = tableNodeStatus.toDealDataList!!.mapNotNull { (sqlType, data) ->
                    sqlGenerator.unsafeGenSql(sqlType, data).orElse(null)
                }
                configFlyweight.fileWriter.write(tableName,list,onceFrontRemark = onceFrontRemark)
            }
        }
    }

    fun chain(tableName: String) = Chain(this,tableName)


}

/**
 * 确保依赖的表已处理
 */
fun RuleContext.ensureDependTableIsProcessed(tableName: String): Boolean?{
    val dependencyGraph = this.attrs.get(RULE_CONTEXT_DEPEND_TABLE_GRAPH) ?: return null
    if(!dependencyGraph.containsVertex(tableName)){
        return null
    }
    val outgoingEdges = dependencyGraph.outgoingEdgesOf(tableName)
    if(outgoingEdges.isNullOrEmpty()){
        return null
    }

    val tableNodeStatus = this.attrs.get(RULE_CONTEXT_TABLE_NODE_STATUS) ?: return null

    val allProcessed = outgoingEdges.all {
        val target = dependencyGraph.getEdgeTarget(it)
        val targetStatus = tableNodeStatus[target]
        targetStatus?.filterProcessed != false
    }
    return allProcessed
}

/**
 * 最终处理过滤场景时，先根据依赖图查找[tableName]依赖的表是否已处理，若未处理则暂存起来待后续处理
 * 若依赖表都已处理或无法处理，则直接处理当前[tableName]的数据。
 *
 * 若当前表数据满足任一条件：
 *  - 存在过滤规则，且匹配
 *  - 关联值出现在 依赖表的过滤数据中
 *
 * 则当前表数据也会被标识为过滤数据，收集起来后续统一处理，
 * 否则则直接生成处理
 */
fun ConfigFlyweight.filterDealData(tableName: String,dataList: TableRowSqlGenList,tableNodeStatus: TableNodeStatus): TableRowSqlGenList{
    val filterRules = ruleResolver.getMatchRules(tableName, FilterRule::class)

    // 获取所有的入度边
    val dependGraph = ruleResolver.context.attrs.get(RULE_CONTEXT_DEPEND_TABLE_GRAPH)
    val outgoingEdges = if(dependGraph?.containsVertex(tableName) == true){
        dependGraph.outgoingEdgesOf(tableName) ?: emptyList()
    }else{
        emptyList<TableLink>()
    }

    val tableNodeStatusMap = ruleResolver.context.attrs.get(RULE_CONTEXT_TABLE_NODE_STATUS)

    val toFilterDataList = mutableListOf<Pair<SqlType<*>, Collection<Row>>>()
    val toDirectDealList = mutableListOf<Pair<SqlType<*>, Collection<Row>>>()

    dataList.forEach { (sqlType, data) ->
        val (toFilter, toDeal) = data.partition { row ->
            // 条件1：存在过滤规则，且匹配
            val any = filterRules.any { rule ->
                row.computeElResultAsTrue(rule.condition)
            }
            if(any){
                return@partition true
            }
            // 条件2: 关联值出现在 依赖表的过滤数据中
            // 从 outgoing中找是否有匹配
            outgoingEdges.any { edge ->
                val target = dependGraph!!.getEdgeTarget(edge)
                isRowMatchChange(row,edge,tableNodeStatusMap?.get(target))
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
 * 判断当前行数据关联值 是否出现在 依赖表的 过滤数据中
 */
fun isRowMatchChange(row: Row,tableLink: TableLink,targetTableNodeStatus: TableNodeStatus?): Boolean{
    val targetToDealTableList = targetTableNodeStatus?.toDealDataList
    if(targetToDealTableList.isNullOrEmpty()){
        return false
    }

    // 遍历所有关联条件
    for (whereMap in tableLink.whereList) {
        // 如果关联条件只有自身属性条件，无关联他表字段条件，则不匹配
        var hasRelationTargetTable = false
        val match = whereMap.all { (column,pair) ->
            if(!hasRelationTargetTable){
                hasRelationTargetTable = pair.first
            }
            val rowValue = row[column]?.toString()
            if(pair.first){
                // 去依赖表的过滤数据中寻找对应关联字段的值是否匹配
                targetToDealTableList.any { (_,targetRows)->
                    targetRows.any { targetRow ->
                        (targetRow.sourceRow?: targetRow)[pair.second]?.toString() == rowValue
                    }
                }
            }else{
                // 直接对比值
                rowValue == pair.second
            }
        }

        if(match && hasRelationTargetTable){
            return true
        }
    }
    return false
}


/**
 * 最终处理过滤场景时，先根据[graph]查找[tableName]依赖的表是否已处理，若未处理则递归处理依赖表
 * 若依赖表都已处理或无法处理，则直接处理当前[tableName]的数据。
 *
 * 若当前表数据满足任一条件：
 *  - 存在过滤规则，且匹配
 *  - 关联值出现在 依赖表的过滤数据中
 *
 * 则当前表数据也会被标识为过滤数据，收集起来后续统一处理，
 * 否则则直接生成处理
 */
fun ConfigFlyweight.doFinalFilterData(tableName: String,tableNodeStatus: TableNodeStatus,graph: Graph<String, TableLink>,tableNodeStatusMap: Map<String, TableNodeStatus>){
    val filterRules = ruleResolver.getMatchRules(tableName, FilterRule::class)
    // 因为会递归处理，所以这里需要判断是否已处理
    if(tableNodeStatus.filterProcessed != false){
        return
    }
    if(tableNodeStatus.toDealDataList.isNullOrEmpty()){
        tableNodeStatus.filterProcessed = true
        return
    }

    val outgoingEdges = graph.outgoingEdgesOf(tableName) ?: emptyList()

    val toFilterDataList = mutableListOf<Pair<SqlType<*>, Collection<Row>>>()
    val toDirectDealList = mutableListOf<Pair<SqlType<*>, Collection<Row>>>()

    tableNodeStatus.toDealDataList!!.forEach { (sqlType, data) ->
        val (toFilter, toDeal) = data.partition { row ->
            // 条件1：存在过滤规则，且匹配
            val any = filterRules.any { rule ->
                row.computeElResultAsTrue(rule.condition)
            }
            if(any){
                return@partition true
            }
            // 条件2: 关联值出现在 依赖表的过滤数据中
            // 从 outgoing中找是否有匹配
            outgoingEdges.any { edge ->
                val target = graph.getEdgeTarget(edge)
                val targetTableNodeStatus = tableNodeStatusMap[target]
                // 若依赖表尚未处理，则递归处理依赖表
                if(targetTableNodeStatus?.filterProcessed == false){
                    doFinalFilterData(target,targetTableNodeStatus,graph,tableNodeStatusMap)
                }
                isRowMatchChange(row,edge,targetTableNodeStatus)
            }
        }
        toFilterDataList.add(sqlType to toFilter)
        toDirectDealList.add(sqlType to toDeal)
    }
    tableNodeStatus.filterProcessed = true
    tableNodeStatus.toDealDataList = toFilterDataList


    // 直接输出
    if(toFilterDataList.isNotEmpty()){
        val sqlGenerator = this.getSqlGenerator(tableName)
        fileWriter.write(tableName,toDirectDealList.mapNotNull { (sqlType, data) ->
            sqlGenerator.unsafeGenSql(sqlType,data).orElse(null)
        })
    }
}

/**
 * 链式收集数据类
 */
class Chain(private val sqlResultOutputHelper: SqlResultOutputHelper, private val tableName: String){
    private val toDealDataList = mutableListOf<Pair<SqlType<*>, Any?>>()

    /**
     * 有参数的收集数据
     */
    fun <P> collect(sqlType: SqlType<LookupKey<P>>, params: P): Chain{
        toDealDataList.add(sqlType to params)
        return this
    }

    /**
     * 无参数的sql生成
     */
    fun collect(sqlType: SqlType<Unit>): Chain{
        toDealDataList.add(sqlType to null)
        return this
    }


    fun deal(){
        this.sqlResultOutputHelper.deal(tableName,toDealDataList)
    }
}