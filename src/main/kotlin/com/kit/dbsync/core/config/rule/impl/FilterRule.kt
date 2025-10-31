package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.RuleName
import com.kit.dbsync.core.config.rule.impl.support.RULE_CONTEXT_TABLE_NODE_STATUS
import com.kit.dbsync.core.config.rule.impl.support.initTableNodeStatus
import org.springframework.context.annotation.DependsOn
import org.springframework.expression.spel.standard.SpelExpressionParser

/**
 * 使用Spel表达式进行过滤
 */
@RuleName(["filter","filtered","filterBy","where","on"])
class FilterRule(tableName: String, expr: String) : Rule(tableName) {

    val condition = SpelExpressionParser().parseExpression(expr)


    @DependsOn("RelationRule")
    companion object : RuleHelper<FilterRule>(FilterRule::class){
        override fun resolveRule(param: String, mountedTableName: String, context: RuleContext) {
            context.registerRule(FilterRule(mountedTableName, param))
        }


        /**
         * 所有规则解析完成后调用
         */
        override fun afterAllRulesResolved(context: RuleContext) {
            synchronized(RULE_CONTEXT_TABLE_NODE_STATUS){
                initTableNodeStatus(context)
            }
        }
    }
}