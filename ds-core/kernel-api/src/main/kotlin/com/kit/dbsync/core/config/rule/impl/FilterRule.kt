// Created by kitkack on 2026/12/11.
package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.gen.data.loader.DataLoader
import com.kit.dbsync.core.utils.Search

/**
 * 在生成脚本时直接在sql层面拼接条件过滤数据
 *
 * 与[PassRule]的区别：PassRule 是在查询出全部数据后逐行判断（SpEL），
 * 而本规则把条件直接拼接到查询语句的`where`上，被过滤的数据不会从数据库读取，
 * 因此两侧环境都不参与对比、不产生任何语句（适合大数据量表的范围限定）。
 *
 * 规则在构造数据加载器时生效，即仅作用于按配置执行的数据同步（`diffDataOverride` / `fullDataOverride`）；
 * 手动提供数据的场景（`manualDiffDataOverride` / `useDiffData`）不读取本规则。
 * ```yml
 * rules:
 *  - filter: "status = 1 and deleted = 0"
 *  - where: "status = 1 and deleted = 0"  # where为等价别名
 * ```
 */
@Search(["filter", "where"])
class FilterRule(
    lowerMountedTableName: String,
    val condition: String
) : Rule(lowerMountedTableName) {

    companion object : RuleHelper<FilterRule>(FilterRule::class) {
        /**
         * 解析[param]得到规则，其中[lowerMountedTableName]只存在于在表下的rules配置解析环境重
         */
        override fun resolveRule(param: String, lowerMountedTableName: String, context: RuleContext) {
            val condition = param.trim()
            require(condition.isNotEmpty()) {
                "表${lowerMountedTableName}的filter规则条件不能为空"
            }
            context.registerRule(FilterRule(lowerMountedTableName, condition))
        }
    }
}

/**
 * 合并多条过滤规则为一个sql条件：多条之间按`and`连接，每条单独加括号，
 * 避免条件中存在`or`时与外层条件产生优先级歧义；无规则时返回null
 */
fun List<FilterRule>.mergeCondition(): String? {
    if (this.isEmpty()) {
        return null
    }
    return joinToString(separator = FILTER_CONDITION_SEPARATOR) { rule ->
        "(${rule.condition})"
    }
}

/**
 * 按[filterRuleList]在sql层面追加过滤条件，返回过滤后的加载器，无规则时返回自身
 *
 * 返回的新加载器由当前加载器托管生命周期，因此关闭当前加载器即可连带释放，
 * 调用方应继续持有原加载器。
 */
fun DataLoader.withFilterRules(filterRuleList: List<FilterRule>): DataLoader {
    val condition = filterRuleList.mergeCondition() ?: return this
    return withCondition(condition)
}

/**
 * 多条过滤条件的连接符
 */
private const val FILTER_CONDITION_SEPARATOR = " and "
