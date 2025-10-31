package com.kit.dbsync.core.config.rule

import com.kit.dbsync.core.config.AttrHolder
import com.kit.dbsync.core.config.Lookup
import com.kit.dbsync.core.config.LookupKey
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.utils.requireNotBlank
import java.util.UUID
import kotlin.reflect.KClass

internal val RULE_HELPER_NAME = Lookup<String>("name")
internal val RULE_HELPER_DEPEND_ON = Lookup<Set<String>>("dependOn")
internal val RULE_HELPER_ORDER = Lookup<Int>("order")


abstract class RuleHelper<T: Rule>(private val clazz: KClass<T>){
    internal val attrs = AttrHolder()


    val friendlyRuleName : String by lazy {
        val ruleNameAn = clazz.annotations.first{
            it is RuleName
        } as RuleName
        "${clazz.simpleName}[${ruleNameAn.names.joinToString(","){
            "@$it"
        }}]"
    }

    /**
     * 解析[param]得到规则，其中[mountedTableName]只存在于在表下的rules配置解析环境重
     */
    abstract fun resolveRule(param: String,mountedTableName: String,context: RuleContext)


    /**
     * 所有规则解析完成后调用
     */
    open fun afterAllRulesResolved(context: RuleContext){}

}

abstract class Rule(val tableName: String){
    val ruleId = UUID.randomUUID().toString()
}

annotation class RuleName(val names: Array<String>)


