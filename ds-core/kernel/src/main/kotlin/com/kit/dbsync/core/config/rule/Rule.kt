package com.kit.dbsync.core.config.rule

import com.kit.dbsync.core.utils.Search
import kotlin.reflect.KClass


abstract class RuleHelper<T : Rule>(private val clazz: KClass<T>) {


    val friendlyRuleName: String by lazy {
        val ruleNameAn = clazz.annotations.first {
            it is Search
        } as Search
        "${clazz.simpleName}[${
            ruleNameAn.names.joinToString(",") {
                "@$it"
            }
        }]"
    }

    /**
     * 解析[param]得到规则，其中[lowerMountedTableName]只存在于在表下的rules配置解析环境重
     */
    abstract fun resolveRule(param: String, lowerMountedTableName: String, context: RuleContext)

}

abstract class Rule(val lowerTableName: String)


