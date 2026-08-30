package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.impl.utils.parseParamAsMultiLowerColumns
import com.kit.dbsync.core.utils.Search

/**
 * 在对比字段时忽略某些字段的差异，生成阶段仍会正常输出
 * ```yml
 * rules:
 *  - ignore: id,version
 * ```
 */
@Search(["ignore"])
class IgnoreRule(lowerMountedTableName: String, val lowercaseColumns: Collection<String>) :
    Rule(lowerMountedTableName) {

    companion object : RuleHelper<IgnoreRule>(IgnoreRule::class) {
        /**
         * 解析[param]得到规则，其中[lowerMountedTableName]只存在于在表下的rules配置解析环境重
         */
        override fun resolveRule(param: String, lowerMountedTableName: String, context: RuleContext) {
            val viewDevTable = context.sqlTemplate.viewDevTable(lowerMountedTableName)
            context.registerRule(IgnoreRule(lowerMountedTableName, parseParamAsMultiLowerColumns(param, viewDevTable)))
        }
    }
}