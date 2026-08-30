package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.utils.Search

/**
 * update-statement 参数值
 */
enum class UpdateStatementMode {
    /**
     * 更新差异字段
     */
    UPDATE,

    /**
     * 转换为 delete+insert 语句
     */
    INSERT,

    /**
     * 更新全部字段
     */
    UPDATE_FULL;

    companion object {
        /**
         * 解析 update-statement 参数值
         */
        fun parse(value: String?): UpdateStatementMode {
            val normalized = value?.trim()?.removeSurrounding("<", ">")?.lowercase()
            return when (normalized) {
                null, "", "update" -> UPDATE
                "insert" -> INSERT
                "update-full", "update_full" -> UPDATE_FULL
                else -> error("update-statement参数错误，只支持 update / insert / update-full，当前传入: $value")
            }
        }
    }
}

/**
 * 指定表的更新语句生成方式，优先级高于 generate.update-statement 全局配置
 * ```yml
 * rules:
 *  - update: update-full
 * ```
 */
@Search(["update", "update-statement"])
class UpdateRule(lowerMountedTableName: String, val mode: UpdateStatementMode) : Rule(lowerMountedTableName) {

    companion object : RuleHelper<UpdateRule>(UpdateRule::class) {
        /**
         * 解析[param]得到规则，其中[lowerMountedTableName]只存在于在表下的rules配置解析环境重
         */
        override fun resolveRule(param: String, lowerMountedTableName: String, context: RuleContext) {
            context.registerRule(UpdateRule(lowerMountedTableName, UpdateStatementMode.parse(param)))
        }
    }
}
