package com.kit.dbsync.core.config.rule

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.utils.requireNotBlank
import java.util.UUID
import kotlin.reflect.KClass

abstract class RuleHelper<T: Rule>(private val clazz: KClass<T>){

    val friendlyRuleName : String by lazy {
        val ruleNameAn = clazz.annotations.first{
            it is RuleName
        } as RuleName
        "${clazz.simpleName}[${ruleNameAn.names.joinToString(","){
            "@$it"
        }}]"
    }

    fun createRule(param: String, mountedTableName: String?,sqlTemplate: SqlTemplate):T{
        requireNotBlank(mountedTableName){
            "${friendlyRuleName}规则必须在表的rules下面定义且表名不能为空"
        }
        return resolveRule(param, mountedTableName!!,sqlTemplate)
    }


    /**
     * 解析[param]得到规则，其中[mountedTableName]只存在于在表下的rules配置解析环境重
     */
    abstract fun resolveRule(param: String,mountedTableName: String,sqlTemplate: SqlTemplate): T

}

abstract class Rule(val tableName: String){
    val ruleId = UUID.randomUUID().toString()
}

annotation class RuleName(val names: Array<String>)


