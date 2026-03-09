package com.kit.dbsync.core.config.rule.impl.support

import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.impl.RelationRule
import com.kit.dbsync.core.config.rule.impl.TableColumnRela
import com.kit.dbsync.core.utils.Lookup
import org.jgrapht.Graph
import org.jgrapht.graph.SimpleDirectedGraph
import java.util.*


val RULE_CONTEXT_LOWER_DEPEND_TABLE_GRAPH =
    Lookup<RuleContext, Graph<String, TableLink>>("RULE_CONTEXT_DEPEND_TABLE_GRAPH")

/**
 * 表关联关系
 */
data class TableLink(
    val id: String = UUID.randomUUID().toString(),
    /**
     * 关联条件列表
     * source.column -> (true, target.column)
     * source.column -> (false, value)
     */
    val whereList: MutableList<Map<String, TableColumnRela>> = mutableListOf()
)


internal fun buildDependTableGraph(context: RuleContext) {
    val graph = context.attrs.computeIfAbsent(RULE_CONTEXT_LOWER_DEPEND_TABLE_GRAPH) {
        SimpleDirectedGraph(TableLink::class.java)
    }

    // 获取所有的RelationRule
    @Suppress("UNCHECKED_CAST")
    val relationRules = context.globalTableRules.values.flatten().filterIsInstance<RelationRule>()

    // 构建关联关系图
    relationRules.forEach { rule ->
        val sourceTable = rule.lowerTableName.lowercase()
        val targetTable = (rule.lowerTargetTableName ?: return@forEach).lowercase()

        if (sourceTable == targetTable) {
            // 自关联表不进行处理
            return@forEach
        }


        graph.addVertex(sourceTable)
        graph.addVertex(targetTable)
        var edge = graph.getEdge(sourceTable, targetTable)
        if (edge == null) {
            edge = TableLink()
        } else {
            graph.removeEdge(edge)
        }
        edge.whereList.add(rule.lowerColumnRelationMap)
        // 重新添加
        graph.addEdge(sourceTable, targetTable, edge)
    }
}