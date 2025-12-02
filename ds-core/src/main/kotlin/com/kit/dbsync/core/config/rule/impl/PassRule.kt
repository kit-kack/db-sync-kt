// Created by kitkack on 2025/11/30.
package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.RuleName
import org.springframework.expression.spel.standard.SpelExpressionParser

/**
 * 在生成脚本时跳过一行数据
 * ```yml
 * rules:
 *  - pass: one=123123
 * ```
 */
@RuleName(["pass"])
class PassRule(lowerMountedTableName: String, expr: String) : Rule(lowerMountedTableName) {

    val condition = SpelExpressionParser().parseExpression(expr)

    companion object : RuleHelper<PassRule>(PassRule::class){
        /**
         * 解析[param]得到规则，其中[lowerMountedTableName]只存在于在表下的rules配置解析环境重
         */
        override fun resolveRule(param: String, lowerMountedTableName: String, context: RuleContext) {
            context.registerRule(PassRule(lowerMountedTableName,param))
        }
    }
}