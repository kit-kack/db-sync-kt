// Created by kitkack on 2026/3/24.
package com.kit.dbsync.core.config.rule.supplier

import com.kit.dbsync.core.config.rule.Rule
import kotlin.reflect.KClass

/**
 * 当前表的Rule提供者
 */
interface TableRuleSupplier {
    fun <R : Rule> supplyRules(ruleClass: KClass<R>): List<R>
}

class EmptyTableRuleSupplier private constructor() : TableRuleSupplier {
    override fun <R : Rule> supplyRules(ruleClass: KClass<R>): List<R> {
        return emptyList()
    }

    companion object {
        val INSTANCE = EmptyTableRuleSupplier()
    }
}