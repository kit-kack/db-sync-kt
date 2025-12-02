package com.kit.dbsync.core.config.rule

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.utils.AttrHolder

class RuleContext(internal val sqlTemplate: SqlTemplate) {
        /**
         * 全局规则集： tableName -> ruleList
         */
        internal val globalTableRules = mutableMapOf<String, MutableList<Rule>>()
        /**
         * 全局属性
         */
        internal val attrs = AttrHolder<RuleContext>()

        /**
         * 注册规则
         */
        fun registerRule(rule: Rule){
            globalTableRules
                .computeIfAbsent(rule.lowerTableName.lowercase()) { mutableListOf() }
                .add(rule)
        }

}



