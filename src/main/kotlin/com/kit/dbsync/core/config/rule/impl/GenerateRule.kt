package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.RuleName



enum class GenerateMode{
    /**
     * 全量生成
     */
    FULL,
    /**
     * 增量生成
     */
    DIFF
}
/**
 * 在对比表数据时，指定特定的表可全量生成(FULL)，或者增量生成(DIFF)
 * ```yml
 * rules:
 *   - gen: <FULL> #全量生成
 *   - gen: <DIFF> #增量生成
 * ```
 */
@RuleName(["gen","generate"])
class GenerateRule(tableName: String,val mode: GenerateMode) : Rule(tableName) {

    companion object : RuleHelper<GenerateRule>(GenerateRule::class){
        /**
         * 解析[param]得到规则，其中[mountedTableName]只存在于在表下的rules配置解析环境重
         */
        override fun resolveRule(
            param: String,
            mountedTableName: String,
            context: RuleContext
        ) {
            val mode = try{
                GenerateMode.valueOf(param.slice(1 until param.length - 1).uppercase())
            }catch (_: Exception){
                val supportedModes = GenerateMode.entries.joinToString(","){
                    "<$it>"
                }
                error("${friendlyRuleName}规则参数错误，只支持$supportedModes,当前传入了$param")
            }
            context.registerRule(GenerateRule(mountedTableName,mode))
        }

    }
}