// Created by kitkack on 2026/8/23.
package com.kit.dbsync.core.config.rule


import com.kit.dbsync.core.utils.ClassScanHelper
import com.kit.dbsync.core.utils.Search
import kotlin.reflect.KClass
import kotlin.reflect.full.companionObject
import kotlin.reflect.full.companionObjectInstance
import kotlin.reflect.full.isSubclassOf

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


    companion object {

        /**
         * 全局规则助手lookupMap
         */
        internal val ALL_RULE_HELPER_LOOKUP_MAP by lazy {
            scanAllRuleHelpers()
        }

    }
}


/**
 * 扫描获取所有的Rule对应的RuleHelper
 */
internal fun scanAllRuleHelpers(): Map<String, RuleHelper<*>> {
    val result = ClassScanHelper.scan(Rule::class.java, Rule::class.java.packageName) {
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