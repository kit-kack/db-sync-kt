package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.RuleName

/**
 * 增量生成时，指定[lowercaseColumns]分组下的数据如果有一条数据发生变动，则该[lowercaseColumns]分组下的所有数据进行全量覆盖
 * ```yml
 * rules:
 *   - group: id,name #指定id 和 name 分组
 * ```
 */
@RuleName(["group","groupBy"])
class GroupRule(lowerMountedTableName: String, val lowercaseColumns: List<String>): Rule(lowerMountedTableName) {


    companion object : RuleHelper<GroupRule>(GroupRule::class){
        override fun resolveRule(param: String, lowerMountedTableName: String, context: RuleContext) {
            // 强校验字段必须存在
            val viewDevTable = context.sqlTemplate.viewDevTable(lowerMountedTableName)
            val lowercaseColumns = param.split(",").map {
                it.trim().apply {
                    viewDevTable.assertColumnExist(this)
                }.lowercase()
            }
            context.registerRule(GroupRule(lowerMountedTableName, lowercaseColumns))
        }
    }
}
