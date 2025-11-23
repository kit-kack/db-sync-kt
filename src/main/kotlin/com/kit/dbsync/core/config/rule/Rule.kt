package com.kit.dbsync.core.config.rule

import com.kit.dbsync.core.utils.AttrHolder
import com.kit.dbsync.core.utils.Lookup
import java.util.*
import kotlin.reflect.KClass

internal val RULE_HELPER_NAME = Lookup<RuleHelper<*>,String>("name")
internal val RULE_HELPER_DEPEND_ON = Lookup<RuleHelper<*>,Set<String>>("dependOn")
internal val RULE_HELPER_ORDER = Lookup<RuleHelper<*>,Int>("order")


abstract class RuleHelper<T: Rule>(private val clazz: KClass<T>){
    internal val attrs = AttrHolder<RuleHelper<*>>()


    val friendlyRuleName : String by lazy {
        val ruleNameAn = clazz.annotations.first{
            it is RuleName
        } as RuleName
        "${clazz.simpleName}[${ruleNameAn.names.joinToString(","){
            "@$it"
        }}]"
    }

    /**
     * 解析[param]得到规则，其中[lowerMountedTableName]只存在于在表下的rules配置解析环境重
     */
    abstract fun resolveRule(param: String,lowerMountedTableName: String,context: RuleContext)


    /**
     * 所有规则解析完成后调用
     */
    open fun afterAllRulesResolved(context: RuleContext){}

}

abstract class Rule(val lowerTableName: String){
    val ruleId = UUID.randomUUID().toString()
}

annotation class RuleName(val names: Array<String>)


