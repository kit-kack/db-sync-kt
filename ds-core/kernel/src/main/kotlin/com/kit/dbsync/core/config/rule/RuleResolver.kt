package com.kit.dbsync.core.config.rule

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.utils.ClassScanHelper
import com.kit.dbsync.core.utils.requireNotBlank
import kotlin.reflect.KClass
import kotlin.reflect.full.companionObject
import kotlin.reflect.full.companionObjectInstance
import kotlin.reflect.full.isSubclassOf

/**
 * 规则正则表达式
 */
val RULE_REGEX = Regex("^@?(\\w+)(\\(.*\\))$")


class RuleResolver(sqlTemplate: SqlTemplate) {
    companion object {

        /**
         * 全局规则助手lookupMap
         */
        internal val ALL_RULE_HELPER_LOOKUP_MAP by lazy {
            scanAllRuleHelpers()
        }

    }

    /**
     * 规则上下文
     */
    internal val context = RuleContext(sqlTemplate)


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


    fun registerRule(lowerTableName: String, ruleName: String, param: String) {
        val ruleHelper = requireNotNull(ALL_RULE_HELPER_LOOKUP_MAP[ruleName.lowercase()]) {
            "不支持规则@${ruleName}，请配置合法规则"
        }
        requireNotBlank(lowerTableName) {
            "${ruleHelper.friendlyRuleName}规则必须在表的rules下面定义且表名不能为空"
        }
        ruleHelper.resolveRule(param, lowerTableName, context)
    }

    /**
     * 最终完成解析
     */
    fun finalResolve(ruleMap: Map<String, List<*>>) {
        // 注册规则
        ruleMap.forEach { (tableName, ruleTextList) ->
            registerRule(tableName, ruleTextList)
        }
    }


    /**
     * 获取所有符合的规则
     */
    @Suppress("UNCHECKED_CAST")
    fun <R : Rule> getMatchRules(tableName: String, ruleClass: KClass<R>): List<R> {
        return context.globalTableRules[tableName.lowercase()]?.filter { ruleClass.isInstance(it) } as? List<R>
            ?: emptyList()
    }

    inner class InternalTableRuleSupplier(private val tableName: String) : TableRuleSupplier {
        @Suppress("UNCHECKED_CAST")
        override fun <R : Rule> supplyRules(ruleClass: KClass<R>): List<R> {
            return this@RuleResolver.getMatchRules(tableName, ruleClass)
        }
    }


    /**
     * 创建内部表规则提供者
     */
    fun createTableRuleSupplier(tableName: String): TableRuleSupplier {
        return InternalTableRuleSupplier(tableName.lowercase())
    }
}

/**
 * 处理规则变体，返回(ruleName,param)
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


/**
 * 扫描获取所有的Rule对应的RuleHelper
 */
internal fun scanAllRuleHelpers(): Map<String, RuleHelper<*>> {
    val result = ClassScanHelper.scan(Rule::class.java, RuleResolver::class.java.packageName) {
        resolveRuleHelper(it)
    }
    return result

}

/**
 * 解析规则助手
 */
private fun resolveRuleHelper(ruleClass: KClass<*>): RuleHelper<*> {
    // 获取内部的companion
    val companion = ruleClass.companionObject
    require(companion != null && companion.isSubclassOf(RuleHelper::class)) {
        "规则类${ruleClass.qualifiedName}的companion对象不是RuleHelper的子类"
    }
    return ruleClass.companionObjectInstance as RuleHelper<*>
}


