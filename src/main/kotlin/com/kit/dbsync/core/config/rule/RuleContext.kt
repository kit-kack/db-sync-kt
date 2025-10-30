package com.kit.dbsync.core.config.rule

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.model.Row
import org.jgrapht.graph.SimpleDirectedGraph
import org.jgrapht.graph.SimpleDirectedWeightedGraph

class RuleContext(internal val sqlTemplate: SqlTemplate) {
        /**
         * 全局规则集： tableName -> ruleList
         */
        internal val globalTableRules = mutableMapOf<String, MutableList<Rule>>()
        /**
         * 依赖图
         */
        internal val dependencyGraph = SimpleDirectedGraph<String, TableLink>(TableLink::class.java)
        /**
         * 节点状态
         */
        internal val tableNodeStatus = mutableMapOf<String, TableNodeStatus>()

        /**
         * 注册规则
         */
        fun registerRule(tableName: String, rule: Rule){
            globalTableRules
                .computeIfAbsent(tableName.lowercase()) { mutableListOf() }
                .add(rule)
        }


        fun ensureTopTableIsProcessed(tableName: String): Boolean?{
            if(!dependencyGraph.containsVertex(tableName)){
                return null
            }
            val outgoingEdges = dependencyGraph.outgoingEdgesOf(tableName)
            if(outgoingEdges.isNullOrEmpty()){
                return null
            }
            val allProcessed = outgoingEdges.all {
                val target = dependencyGraph.getEdgeTarget(it)
                val targetStatus = tableNodeStatus[target]
                targetStatus?.filterProcessed == true
            }
            return allProcessed
        }
}

data class TableNodeStatus(
    /**
     * null -> 不支持处理 false-> 支持但未处理 true-> 已处理
     */
    var filterProcessed: Boolean? = null,
    var filterChangeList: List<Row>? = null,
    var toDealDataList: List<Pair<SqlType<*>, Any>>? = null,
)


data class TableLink(
    /**
     * 关联条件列表
     * source.column -> (true, target.column)
     * source.column -> (false, value)
     */
    val whereList : List<Map<String, Pair<Boolean, String?>>>
)