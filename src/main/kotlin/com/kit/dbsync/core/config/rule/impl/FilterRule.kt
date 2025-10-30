package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.RuleName
import org.springframework.expression.spel.standard.SpelExpressionParser

/**
 * 使用Spel表达式进行过滤
 */
@RuleName(["filter","filtered","filterBy","where","on"])
class FilterRule(tableName: String, expr: String) : Rule(tableName) {

    val condition = SpelExpressionParser().parseExpression(expr)

    companion object : RuleHelper<FilterRule>(FilterRule::class){
        override fun resolveRule(param: String, mountedTableName: String, sqlTemplate: SqlTemplate): FilterRule {
            return FilterRule(mountedTableName, param)
        }
    }
}