package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.impl.utils.parseParamAsMultiLowerColumns
import com.kit.dbsync.core.utils.Search
import org.springframework.core.annotation.Order


/**
 * 在进行增量数据差异对比，需要根据注解来进行对比，而一些场景下一些配置表并未配置显式主键，这里需要我们手动来指定主键
 * ```yml
 * rules:
 *   - keys: id,name #指定id 和 name 作为联合主键
 *   - keys: <ALL> #指定所有字段作为联合主键
 *
 * ```
 */
@Search(["keys", "primaryKeys"])
class PrimaryKeysRule(lowerMountedTableName: String, val lowercaseKeys: Collection<String>) :
    Rule(lowerMountedTableName) {

    @Order(Int.MAX_VALUE)
    companion object : RuleHelper<PrimaryKeysRule>(PrimaryKeysRule::class) {
        /**
         * 解析[param]得到规则，其中[lowerMountedTableName]只存在于在表下的rules配置解析环境重
         */
        override fun resolveRule(
            param: String,
            lowerMountedTableName: String,
            context: RuleContext
        ) {
            val viewDevTable = context.sqlTemplate.viewDevTable(lowerMountedTableName)
            context.registerRule(
                PrimaryKeysRule(
                    lowerMountedTableName,
                    parseParamAsMultiLowerColumns(param, viewDevTable)
                )
            )
        }
    }
}