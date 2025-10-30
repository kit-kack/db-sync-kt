package com.kit.dbsync.core.config.rule

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.kitool.common.StringUtils
import org.jgrapht.graph.SimpleDirectedGraph
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.core.type.filter.AssignableTypeFilter
import kotlin.reflect.KClass
import kotlin.reflect.full.companionObject
import kotlin.reflect.full.companionObjectInstance
import kotlin.reflect.full.isSubclassOf

/**
 * 规则正则表达式
 */
val RULE_REGEX = Regex("^@?(\\w+)(\\(.*\\))$")


class RuleResolver(private val sqlTemplate: SqlTemplate) {
    companion object {
        /**
         * 全局规则助手lookupMap
         */
        val ruleHelperLookupMap: Map<String, RuleHelper<*>> by lazy {
            scanAllRules()
        }


        class RuleContext(internal val sqlTemplate: SqlTemplate) {
            /**
             * 全局规则集： tableName -> ruleList
             */
            internal val globalTableRules = mutableMapOf<String, MutableList<Rule>>()
            /**
             * 依赖图
             */
            internal val dependencyGraph = SimpleDirectedGraph<String, String>(String::class.java)



            /**
             * 注册规则
             */
            fun registerRule(tableName: String, rule: Rule){
                globalTableRules
                    .computeIfAbsent(tableName.lowercase()) { mutableListOf() }
                    .add(rule)
            }
        }
    }

    /**
     * 规则上下文
     */
    private val context = RuleContext(sqlTemplate)


    /**
     * 注册规则
     */
    fun registerRule(tableName: String, ruleTextList: List<*>){
        ruleTextList.forEach { ruleVariant ->
            val (ruleName, param) = handleRuleVariant(ruleVariant)
            val ruleHelper = requireNotNull(ruleHelperLookupMap[ruleName.lowercase()]){
                "不支持规则@${ruleName}，请配置合法规则"
            }
            ruleHelper.createRule(param,tableName,this.sqlTemplate)
        }
    }


    /**
     * 获取首个匹配规则
     */
    @Suppress("UNCHECKED_CAST")
    fun <R: Rule> getFirstMatchRule(tableName: String, ruleClass: KClass<R>): R?{
        return context.globalTableRules[tableName.lowercase()]?.firstOrNull { ruleClass.isInstance(it) } as R?
    }

    /**
     * 获取所有符合的规则
     */
    @Suppress("UNCHECKED_CAST")
    fun <R: Rule> getMatchRules(tableName: String, ruleClass: KClass<R>): List<R>{
        return context.globalTableRules[tableName.lowercase()]?.filter { ruleClass.isInstance(it) } as? List<R> ?: emptyList()
    }

    /**
     * 获取所有符合的规则
     */
    fun getAllMatchRule(tableName: String, vararg ruleClasses: KClass<out Rule>): List<Rule>{
        return context.globalTableRules[tableName.lowercase()]?.filter {
            ruleClasses.any { ruleClass -> ruleClass.isInstance(it) }
        } ?: emptyList()

    }

}

/**
 * 处理规则变体，返回(ruleName,param)
 */
private fun handleRuleVariant(ruleVariant: Any?): Pair<String,String>{
    if(ruleVariant is String){
        val ruleText = ruleVariant.trim()
        val matchEntire = RULE_REGEX.matchEntire(ruleText)
        checkNotNull(matchEntire){
            "规则格式错误: $ruleText,必须为xxx(...) 或者 @xxx(...)格式"
        }
        val (ruleName, param) = matchEntire.destructured
        return ruleName to param
    }

    if(ruleVariant is Map<*,*>){
        // 取首个
        val (ruleName, param) = ruleVariant.entries.first()
        return ruleName as String to (param as String).trim()
    }

    error("不支持的规则类型: $ruleVariant")
}


/**
 * 扫描获取所有的Rule对应的RuleHelper
 */
internal fun scanAllRules(): Map<String, RuleHelper<*>>{
    val lookupMap = mutableMapOf<String, RuleHelper<*>>()
    // 扫描所有rule实现类
    val scanner = ClassPathScanningCandidateComponentProvider(false)
    scanner.addIncludeFilter(AssignableTypeFilter(Rule::class.java))
    val components= scanner.findCandidateComponents(RuleResolver::class.java.packageName)

    for (beanDefinition in components) {
        val ruleClass = Class.forName(beanDefinition.beanClassName!!).kotlin

        // 获取内部的companion
        val companion = ruleClass.companionObject
        require(companion != null && companion.isSubclassOf(RuleHelper::class)){
            "规则类${beanDefinition.beanClassName!!}的companion对象不是RuleHelper的子类"
        }

        val ruleHelper = ruleClass.companionObjectInstance as RuleHelper<*>

        // 获取@RuleName注解
        val ruleName = ruleClass.annotations.first { it is RuleName } as RuleName

        ruleName.names.forEach {
            lookupMap[it] = ruleHelper
            // 转小写
            lookupMap[it.lowercase()] = ruleHelper
            // 转下划线
            lookupMap[StringUtils.toUnderlineCase(it).lowercase()] = ruleHelper
            // 转短横线
            lookupMap[StringUtils.toStrikeThroughCase(it).lowercase()] = ruleHelper
        }
    }

    return lookupMap

}