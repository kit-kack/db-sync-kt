// Created by kitkack on 2025/11/30.
package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.utils.Search
import org.springframework.expression.Expression
import org.springframework.expression.spel.standard.SpelExpressionParser

/**
 * 在生成脚本时跳过一行数据
 * ```yml
 * rules:
 *  - pass: one=123123
 * ```
 */
@Search(["pass"])
class PassRule(
    lowerMountedTableName: String,
    expr: String,
    val condition: Expression = SpelExpressionParser().parseExpression(expr)
) : Rule(lowerMountedTableName) {

    companion object : RuleHelper<PassRule>(PassRule::class){
        /**
         * 解析[param]得到规则，其中[lowerMountedTableName]只存在于在表下的rules配置解析环境重
         */
        override fun resolveRule(param: String, lowerMountedTableName: String, context: RuleContext) {
            val expressionParser = context.sqlTemplate.configFlyweight.expressionParser
            context.registerRule(PassRule(lowerMountedTableName,param,expressionParser.parseExpression(param)))
        }
    }
}