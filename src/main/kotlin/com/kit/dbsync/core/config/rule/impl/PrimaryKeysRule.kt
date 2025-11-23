package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.RuleName
import org.springframework.core.annotation.Order


const val ALL_MAGIC_VALUE = "<ALL>"

/**
 * 在进行增量数据差异对比，需要根据注解来进行对比，而一些场景下一些配置表并未配置显式主键，这里需要我们手动来指定主键
 * ```yml
 * rules:
 *   - keys: id,name #指定id 和 name 作为联合主键
 *   - keys: <ALL> #指定所有字段作为联合主键
 *
 * ```
 */
@RuleName(["keys","primaryKeys"])
class PrimaryKeysRule(lowerMountedTableName: String,val lowercaseKeys: List<String>?, val all: Boolean = false) : Rule(lowerMountedTableName) {

    @Order(Int.MAX_VALUE)
    companion object : RuleHelper<PrimaryKeysRule>(PrimaryKeysRule::class){
        /**
         * 解析[param]得到规则，其中[lowerMountedTableName]只存在于在表下的rules配置解析环境重
         */
        override fun resolveRule(
            param: String,
            lowerMountedTableName: String,
            context: RuleContext
        ) {

            val isAll = ALL_MAGIC_VALUE.equals(param, ignoreCase = true)
            if(isAll){
                context.registerRule(PrimaryKeysRule(lowerMountedTableName, null, all = true))
                return
            }

            // 强校验字段必须存在
            val viewDevTable = context.sqlTemplate.viewDevTable(lowerMountedTableName)
            val lowercaseColumns = param.split(",").map {
                it.trim().apply {
                    viewDevTable.assertColumnExist(this)
                }.lowercase()
            }

            context.registerRule( PrimaryKeysRule(lowerMountedTableName,lowercaseColumns))
        }
    }
}
