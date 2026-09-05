package com.kit.dbsync.core.config.rule

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.supplier.RuleSupplier
import com.kit.dbsync.core.utils.requireNotBlank
import kotlin.reflect.KClass



open class RuleResolver(sqlTemplate: SqlTemplate): RuleSupplier {


    /**
     * 规则上下文
     */
    internal val context = RuleContext(sqlTemplate)


    /**
     * 为单表注册单条规则
     */
    fun registerRule(lowerTableName: String, ruleName: String, param: String) {
        val ruleHelper = requireNotNull(RuleHelper.ALL_RULE_HELPER_LOOKUP_MAP[ruleName.lowercase()]) {
            "不支持规则@${ruleName}，请配置合法规则"
        }
        requireNotBlank(lowerTableName) {
            "${ruleHelper.friendlyRuleName}规则必须在表的rules下面定义且表名不能为空"
        }
        ruleHelper.resolveRule(param, lowerTableName, context)
    }

    /**
     * 为多张表注册多条规则
     */
    fun registerRules(ruleMap: Map<String, List<*>>) {
        // 注册规则
        ruleMap.forEach { (tableName, ruleTextList) ->
            registerRule(tableName, ruleTextList)
        }
    }

    /**
     * 注册规则
     */
    private fun registerRule(tableName: String, ruleTextList: List<*>) {
        val lowerTableName = tableName.lowercase()
        ruleTextList.forEach { ruleVariant ->
            val (ruleName, param) = handleRuleVariant(ruleVariant)
            this.registerRule(lowerTableName, ruleName, param)
        }
    }


    /**
     * 获取所有符合的规则
     */
    @Suppress("UNCHECKED_CAST")
    override fun <R : Rule> supplyRules(tableName: String, ruleClass: KClass<R>): List<R> {
        return context.globalTableRules[tableName.lowercase()]?.filter { ruleClass.isInstance(it) } as? List<R>
            ?: emptyList()
    }
}
/**
 * 规则正则表达式
 */
private val RULE_REGEX = Regex("^@?(\\w+)(\\(.*\\))$")

/**
 * 处理规则变体，返回(ruleName,param)
 * 其中可能格式如下(以yaml场景为例)：
 * ```yaml
 * - rule1(...)
 * - @rule2(...)
 * - rule3: ...
 * ```
 */
private fun handleRuleVariant(ruleVariant: Any?): Pair<String, String> {
    if (ruleVariant is String) {
        val ruleText = ruleVariant.trim()
        val matchEntire = RULE_REGEX.matchEntire(ruleText)
        checkNotNull(matchEntire) {
            "规则格式错误: $ruleText,必须为xxx(...) 或者 @xxx(...)格式"
        }
        val (ruleName, param) = matchEntire.destructured
        return ruleName to param
    }

    if (ruleVariant is Map<*, *>) {
        // 取首个
        val (ruleName, param) = ruleVariant.entries.first()
        return ruleName as String to (param as String).trim()
    }

    error("不支持的规则类型: $ruleVariant")
}




