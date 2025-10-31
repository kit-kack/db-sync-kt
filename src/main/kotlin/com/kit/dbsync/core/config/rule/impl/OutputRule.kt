package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.RuleName




@RuleName(["output"])
class OutputRule(tableName: String) : Rule(tableName) {
    companion object : RuleHelper<OutputRule>(OutputRule::class){
        override fun resolveRule(param: String, mountedTableName: String, context: RuleContext) {
            context.registerRule(OutputRule(mountedTableName))
        }
    }
}