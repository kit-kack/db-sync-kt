package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleResolver
import com.kit.dbsync.core.config.rule.supplier.TableRuleSupplier
import kotlin.reflect.KClass


interface TableRuleRegistrySupport {
    fun rule(ruleName: String, params: String)

    fun <R : Rule> rule(rule: R)
}


class MutableTableRuleSupplier(val configFlyweight: ConfigFlyweight, val lowerTableName: String) : TableRuleSupplier,
    TableRuleRegistrySupport {
    private val ruleResolver = RuleResolver(configFlyweight.sqlTemplate)
    private val ruleInstanceList = mutableListOf<Rule>()

    @Suppress("UNCHECKED_CAST")
    override fun <R : Rule> supplyRules(ruleClass: KClass<R>): List<R> {
        val result = mutableListOf<R>()
        // 1.先取 ruleInstance
        val ruleInstance = ruleInstanceList.filter { ruleClass.isInstance(it) } as List<R>
        result.addAll(ruleInstance)
        // 2.再读取 ruleResolver
        val matchRules = this.ruleResolver.supplyRules(lowerTableName, ruleClass)
        result.addAll(matchRules)
        return result
    }

    override fun rule(ruleName: String, params: String) {
        ruleResolver.registerRule(lowerTableName, ruleName, params)
    }

    override fun <R : Rule> rule(rule: R) {
        ruleInstanceList.add(rule)
    }
}