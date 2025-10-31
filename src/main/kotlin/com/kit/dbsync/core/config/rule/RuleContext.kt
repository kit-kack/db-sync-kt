package com.kit.dbsync.core.config.rule

import com.kit.dbsync.core.config.AttrHolder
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
         * 全局属性
         */
        internal val attrs = AttrHolder()

        /**
         * 注册规则
         */
        fun registerRule(rule: Rule){
            globalTableRules
                .computeIfAbsent(rule.tableName.lowercase()) { mutableListOf() }
                .add(rule)
        }

}



