package com.kit.dbsync.core.config.rule.impl.support

import com.kit.dbsync.core.config.Lookup
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.impl.FilterRule
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.utils.traverseAllIncomingVertex
import java.util.concurrent.ConcurrentHashMap


/**
 * 节点状态
 */
val RULE_CONTEXT_TABLE_NODE_STATUS = Lookup<RuleContext,MutableMap<String, TableNodeStatus>>("RULE_CONTEXT_TABLE_NODE_STATUS")

/**
 * 表节点状态
 */
data class TableNodeStatus(
    /**
     * null -> 不支持处理 false-> 支持但未处理 true-> 已处理
     */
    var filterProcessed: Boolean? = null,
    var filterChangeList: List<Row> = mutableListOf(),
    var toDealDataList: List<Pair<SqlType<*>, Collection<Row>>>? = null,
)


/**
 * 初始化表节点状态,支持过滤的节点标为false（后续待处理）
 */
fun initTableNodeStatus(context: RuleContext){
    val tableNodeStatusMap = context.attrs.computeIfAbsent(RULE_CONTEXT_TABLE_NODE_STATUS){
        ConcurrentHashMap<String, TableNodeStatus>()
    }
    @Suppress("UNCHECKED_CAST")
    val filterRules = context.globalTableRules.values.flatten().filter { it is FilterRule } as List<FilterRule>
    val graph = context.attrs.get(RULE_CONTEXT_DEPEND_TABLE_GRAPH)

    filterRules.forEach { rule ->
        tableNodeStatusMap.computeIfAbsent(rule.tableName){
            TableNodeStatus()
        }.filterProcessed = false

        // 下游节点同样后续需要处理
        graph?.traverseAllIncomingVertex(rule.tableName){ prev, _ ->
            tableNodeStatusMap.computeIfAbsent(prev){
                TableNodeStatus()
            }.filterProcessed = false
        }
    }

}


