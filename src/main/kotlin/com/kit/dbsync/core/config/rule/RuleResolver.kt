package com.kit.dbsync.core.config.rule

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.utils.isReachable
import com.kit.dbsync.core.utils.requireNotBlank
import com.kit.kitool.common.StringUtils
import org.jgrapht.graph.SimpleDirectedGraph
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.context.annotation.DependsOn
import org.springframework.core.annotation.Order
import org.springframework.core.type.filter.AssignableTypeFilter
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

        private val log = LoggerFactory.getLogger(RuleResolver::class.java)
        /**
         * 全局规则助手lookupMap
         */
        private val allRuleMap by lazy {
            scanAllRules()
        }

        /**
         * 全局规则助手lookupMap
         */
        val ruleHelperLookupMap by lazy {
            allRuleMap.first
        }

        /**
         * 全局规则助手列表
         */
        val ruleHelperList by lazy {
            allRuleMap.second.also {
                log.info("Rule Helper List: {}", it)
            }
        }

    }

    /**
     * 规则上下文
     */
    internal val context = RuleContext(sqlTemplate)


    /**
     * 注册规则
     */
    fun registerRule(tableName: String, ruleTextList: List<*>){
        val lowerTableName = tableName.lowercase()
        ruleTextList.forEach { ruleVariant ->
            val (ruleName, param) = handleRuleVariant(ruleVariant)
            val ruleHelper = requireNotNull(ruleHelperLookupMap[ruleName.lowercase()]){
                "不支持规则@${ruleName}，请配置合法规则"
            }
            requireNotBlank(lowerTableName){
                "${ruleHelper.friendlyRuleName}规则必须在表的rules下面定义且表名不能为空"
            }
            ruleHelper.resolveRule(param,lowerTableName,context)
        }
    }

    /**
     * 最终完成解析
     */
    fun finalResolve(runtimeTableRuleList: List<RuntimeTableRule>?){
        // 注册运行时规则
        runtimeTableRuleList?.forEach { (tableName,ruleName,param) ->
            val ruleHelper = requireNotNull(ruleHelperLookupMap[ruleName.lowercase()]){
                "不支持规则@${ruleName}，请配置合法规则"
            }
            ruleHelper.resolveRule(param,tableName,context)
        }
        ruleHelperList.forEach {
            it.afterAllRulesResolved(context)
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
internal fun scanAllRules(): Pair<Map<String, RuleHelper<*>>, List<RuleHelper<*>>>{
    val lookupMap = mutableMapOf<String, RuleHelper<*>>()
    val list = mutableListOf<RuleHelper<*>>()
    // 扫描所有rule实现类
    val scanner = ClassPathScanningCandidateComponentProvider(false)
    scanner.addIncludeFilter(AssignableTypeFilter(Rule::class.java))
    val components= scanner.findCandidateComponents(RuleResolver::class.java.packageName)

    for (beanDefinition in components) {
        val ruleClass = Class.forName(beanDefinition.beanClassName!!).kotlin

        // 获取规则助手
        val ruleHelper = resolveRuleHelper(ruleClass)
        list.add(ruleHelper)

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
    resortRuleHelperList(list)

    return lookupMap to list

}

/**
 * 解析规则助手
 */
private fun resolveRuleHelper(ruleClass: KClass<*>): RuleHelper<*>{
    // 获取内部的companion
    val companion = ruleClass.companionObject
    require(companion != null && companion.isSubclassOf(RuleHelper::class)){
        "规则类${ruleClass.qualifiedName}的companion对象不是RuleHelper的子类"
    }

    val simpleName = StringUtils.toBigCamelCase(ruleClass.simpleName!!)
    val ruleHelper = ruleClass.companionObjectInstance as RuleHelper<*>

    ruleHelper.attrs.set(RULE_HELPER_NAME,simpleName)
    // 解析 Spring DependOn 和 Order注解
    val dependsOn = companion.annotations.firstOrNull { it is DependsOn } as DependsOn?
    if(dependsOn != null){
        ruleHelper.attrs.set(RULE_HELPER_DEPEND_ON,dependsOn.value.map {
                StringUtils.toBigCamelCase(it)
        }.toSet())
    }
    val order = companion.annotations.firstOrNull { it is Order } as Order?
    if(order != null){
        ruleHelper.attrs.set(RULE_HELPER_ORDER,order.value)
    }


    return ruleHelper
}


/**
 * 根据前面解析的[DependsOn]和[Order]属性来排序列表
 */
private fun resortRuleHelperList(list: MutableList<RuleHelper<*>>){
    // 先根据Order排序,Order值越大,排的越前
    list.sortByDescending { it.attrs.get(RULE_HELPER_ORDER) ?: 0 }
    // 根据DependOn排序
    val dependGraph = SimpleDirectedGraph<String, String>(String::class.java)
    // 构建依赖图
    list.forEach {
        val dependsOn = it.attrs.get(RULE_HELPER_DEPEND_ON) ?: return@forEach
        val helperName = it.attrs.get(RULE_HELPER_NAME)!!
        dependGraph.addVertex(helperName)
        dependsOn.forEach { dependOn ->
            dependGraph.addVertex(dependOn)
            dependGraph.addEdge(helperName, dependOn)
        }
    }

    // 进行排序
    list.sortWith(Comparator { h1, h2 ->
        val h1Name = h1.attrs.get(RULE_HELPER_NAME)!!
        val h2Name = h2.attrs.get(RULE_HELPER_NAME)!!
        if(dependGraph.isReachable(h1Name,h2Name)){
            1
        }else if(dependGraph.isReachable(h2Name,h1Name)){
            -1
        }else{
            0
        }
    })
}

/**
 * 运行时规则
 */
data class RuntimeTableRule(val tableName: String,val ruleName: String,val param: String)
