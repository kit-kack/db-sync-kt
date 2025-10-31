package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.RuleName

/**
 * 在生成脚本时忽略某列下的变动
 * ```yml
 * rules:
 *  - ignore: one=123123
 * ```
 */
@RuleName(["ignore"])
class IgnoreRule(tableName: String, val columnName: String, val ignoreValueList: List<Any?>) : Rule(tableName) {


    companion object : RuleHelper<IgnoreRule>(IgnoreRule::class){
        /**
         * 解析[param]得到规则，其中[mountedTableName]只存在于在表下的rules配置解析环境重
         */
        override fun resolveRule(param: String, mountedTableName: String, context: RuleContext) {
            val (columnName,ignoreValues) = param.split("=",limit = 2)
            // 校验列名是否存在
            val table = context.sqlTemplate.viewDevTable(mountedTableName)
            table.assertColumnExist(columnName)
            // 判断 ignoreValueList 是否为[..]形式
            val ignoreValueList = ignoreValues.trim().let {
                if(it.startsWith("[") && it.endsWith("]")){
                    it.substring(1, it.length - 1).split(",")
                }else{
                    listOf(it)
                }
            }
            context.registerRule(IgnoreRule(mountedTableName,columnName,ignoreValueList))
        }
    }
}