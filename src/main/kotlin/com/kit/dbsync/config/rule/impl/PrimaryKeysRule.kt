package com.kit.dbsync.config.rule.impl

import com.kit.dbsync.config.SqlTemplate
import com.kit.dbsync.config.rule.Rule
import com.kit.dbsync.config.rule.RuleHelper
import com.kit.dbsync.config.rule.RuleName


const val ALL_MAGIC_VALUE = "<ALL>"


@RuleName(["keys","primaryKeys"])
class PrimaryKeysRule(tableName: String,val keys: List<String>?, val all: Boolean = false) : Rule(tableName) {

    companion object : RuleHelper<PrimaryKeysRule>(PrimaryKeysRule::class){
        /**
         * 解析[param]得到规则，其中[mountedTableName]只存在于在表下的rules配置解析环境重
         */
        override fun resolveRule(
            param: String,
            mountedTableName: String,
            sqlTemplate: SqlTemplate
        ): PrimaryKeysRule {

            val isAll = ALL_MAGIC_VALUE.equals(param, ignoreCase = true)
            if(isAll){
                return PrimaryKeysRule(mountedTableName, null, all = true)
            }

            // 强校验字段必须存在
            val viewDevTable = sqlTemplate.viewDevTable(mountedTableName)
            val columns = param.split(",").map {
                it.trim().apply {
                    viewDevTable.assertColumnExist(this)
                }
            }

            return PrimaryKeysRule(mountedTableName,columns)
        }
    }
}