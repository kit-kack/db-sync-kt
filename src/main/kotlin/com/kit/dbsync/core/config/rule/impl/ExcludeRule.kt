package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.RuleName


/**
 * 比较判断时忽略某列下的变动
 */
@RuleName(["exclude"])
class ExcludeRule(lowerMountedTableName: String,val lowercaseColumns: List<String>) : Rule(lowerMountedTableName) {



    companion object : RuleHelper<ExcludeRule>(ExcludeRule::class){
        /**
         * 解析[param]得到规则，其中[lowerMountedTableName]只存在于在表下的rules配置解析环境重
         */
        override fun resolveRule(param: String, lowerMountedTableName: String, context: RuleContext) {
            // 强校验字段必须存在
            val viewDevTable = context.sqlTemplate.viewDevTable(lowerMountedTableName)
            val lowercaseColumns = param.split(",").map {
                it.trim().apply {
                    viewDevTable.assertColumnExist(this)
                }.lowercase()
            }
            context.registerRule(ExcludeRule(lowerMountedTableName,lowercaseColumns))
        }
    }
}
