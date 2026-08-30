// Created by kitkack on 2026/8/23.
package com.kit.dbsync.core.config.rule.supplier

import com.kit.dbsync.core.config.rule.Rule
import kotlin.reflect.KClass

/**
 * 全部表的supplier
 */
interface RuleSupplier {
    fun <R : Rule> supplyRules(tableName: String,ruleClass: KClass<R>): List<R>


    /**
     * 创建内部表规则提供者
     */
    fun createTableRuleSupplier(tableName: String): TableRuleSupplier {
        return InternalTableRuleSupplier(this,tableName)
    }


    class InternalTableRuleSupplier(private val ruleSupplier: RuleSupplier,private val tableName: String) : TableRuleSupplier {
        @Suppress("UNCHECKED_CAST")
        override fun <R : Rule> supplyRules(ruleClass: KClass<R>): List<R> {
            return ruleSupplier.supplyRules(tableName,ruleClass)
        }
    }
}