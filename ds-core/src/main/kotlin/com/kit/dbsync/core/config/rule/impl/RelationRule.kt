package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.RuleName
import com.kit.dbsync.core.config.rule.impl.support.RULE_CONTEXT_LOWER_DEPEND_TABLE_GRAPH
import com.kit.dbsync.core.config.rule.impl.support.buildDependTableGraph
import com.kit.dbsync.core.utils.requireNotBlank
import org.springframework.core.annotation.Order


val AND_MAGIC_SYMBOLS_REGEX = Regex("(&&)|(and)|(,)", RegexOption.IGNORE_CASE)

val OPERATOR_MAGIC_SYMBOLS_REGEX = Regex("(->)|(<-)|(=)", RegexOption.IGNORE_CASE)


class TableWithColumnOrValue(
    // 表字段情况
    val lowerTableName: String? = null,
    val lowerColumn: String? = null,

    // 值情况
    val staticValue: String? = null
)


class TableColumnRela(
    /**
     * 关联其他表的字段(优先)
     */
    val lowerLinkColumn: String? = null,
    /**
     * 关联静态值
     */
    val linkValue: String? = null
)

/**
 * 目前效果等于[GroupRule]规则
 *
 * 指定两张表字段之间的关联关系
 *
 * 参数示例:
 *
 * ```yml
 * rules:
 *    # A表字段a1 关联了 B表字段b1 （B表字段b1为父表字段）
 *  - ref: a.a1 -> b.b1
 *    # 如果是在A表下配置该规则: B表字段b1 关联了 A表字段a1 （A表字段a1为父表字段）（$会自动解析为当前配置所在表名）
 *  - ref: $.a1 <- b.b1
 *    # 可以多个字段关联
 *  - ref: a.a1 -> b.b1 && a.a2 -> b.b2 && a.a3 = 'xxx'
 *    # 树层级结构表一般是关联自身
 *  - ref: $.parent_id -> $.id
 * ```
 *
 * 注意点：
 *  1. 只能最多两张表进行关联
 *  2. 字段关联只能是单向的，不能双向关联
 *
 */
@RuleName(["ref","relation"])
class RelationRule(
    lowerSourceTableName: String,
    val lowerTargetTableName: String?,
    val lowerColumnRelationMap: Map<String, TableColumnRela>,// column(source table) -> (isColumnOrElseValue, column(target table)OrElseValue)
) : Rule(lowerSourceTableName) {


    @Order(100)
    companion object : RuleHelper<RelationRule>(RelationRule::class){
        override fun resolveRule(param: String, lowerMountedTableName: String, context: RuleContext) {
            val subRuleList = param.split(AND_MAGIC_SYMBOLS_REGEX)

            val dealingRule = DealingRelationRule(context.sqlTemplate)

            for(subRule in subRuleList){
                // 移除外部可能的括号
                val trimmedSubRule = subRule.trim{
                    it == '(' || it == ')'
                }

                val result = OPERATOR_MAGIC_SYMBOLS_REGEX.find(trimmedSubRule)
                requireNotNull(result){
                    "${friendlyRuleName}规则表达式：${subRule}不存在有效的中间操作符"
                }
                val range = result.range

                val operator = result.value
                val leftPart = requireNotBlank(subRule.substring(0 until range.first).trim()){
                    "关联规则表达式：${subRule}左部不能为空"
                }

                // 其中左侧必须为表字段
                val leftColumn = resolveColumn(leftPart,lowerMountedTableName)


                val rightPart = requireNotBlank(subRule.substring(range.last + 1).trim()){
                    "关联规则表达式：${subRule}右部不能为空"
                }

                // 在等于操作符的情况下右侧为字面值，否则为表字段
                val rightColumnOrElseValue = if(operator == "="){
                    TableWithColumnOrValue(staticValue = rightPart)
                }else {
                    resolveColumn(rightPart,lowerMountedTableName)
                }

                if(operator == "<-"){
                    dealingRule.pointTo(rightColumnOrElseValue,leftColumn)
                } else {
                    dealingRule.pointTo(leftColumn,rightColumnOrElseValue)
                }
            }

            context.registerRule(RelationRule(requireNotBlank(dealingRule.lowerSourceTableName),dealingRule.lowerTargetTableName,dealingRule.lowerColumnRelationMap))
        }


        /**
         * 所有规则解析完成后调用
         */
        override fun afterAllRulesResolved(context: RuleContext) {
            // 建立依赖图
            synchronized(RULE_CONTEXT_LOWER_DEPEND_TABLE_GRAPH){
                buildDependTableGraph(context)
            }
        }

        private data class DealingRelationRule(
            val sqlTemplate: SqlTemplate,
            var lowerSourceTableName: String? = null,
            var lowerTargetTableName: String? = null,
            val lowerColumnRelationMap: MutableMap<String, TableColumnRela> = mutableMapOf(),
        ) {

            fun pointTo(source: TableWithColumnOrValue, target: TableWithColumnOrValue){
                checkTableColumnOrElseValue(source)
                checkTableColumnOrElseValue(target)
                val lowerTableName = requireNotBlank(source.lowerTableName)
                // 校验是否存在多个源
                if(lowerSourceTableName == null){
                    lowerSourceTableName = lowerTableName
                }
                check(lowerSourceTableName == lowerTableName){
                    "${friendlyRuleName}关联规则中存在多个源表${lowerSourceTableName}、${lowerTableName}"
                }
                check(!lowerColumnRelationMap.containsKey(source.lowerColumn)){
                    "${lowerTableName}表${friendlyRuleName}关联规则中${source.lowerColumn}字段存在多个关联条件"
                }

                // 校验是否存在多个target
                if(target.lowerTableName != null){
                    if(lowerTargetTableName == null){
                        lowerTargetTableName = target.lowerTableName
                    }
                    check(lowerTargetTableName == target.lowerTableName){
                        "${friendlyRuleName}关联规则中存在多个目标表${lowerTargetTableName}、${target.lowerTableName}"
                    }
                }

//                check(lowerSourceTableName != lowerTargetTableName){
//                    "${lowerTableName}表${friendlyRuleName}关联规则中不能关联自身表字段"
//                }

                lowerColumnRelationMap[source.lowerColumn!!] = TableColumnRela(
                    lowerLinkColumn = target.lowerColumn,
                    linkValue = target.staticValue
                )
            }


            /**
             * 校验有效性
             */
            private fun checkTableColumnOrElseValue(tcv: TableWithColumnOrValue){
                if(tcv.lowerTableName == null){
                    // 表达式跳过
                    return
                }
                val table = sqlTemplate.viewDevTable(tcv.lowerTableName)
                table.assertColumnExist(tcv.lowerColumn!!)
            }
        }

    }




}

/**
 * 解析表字段，返回 (tableName, columnName)
 */
private fun resolveColumn(columnExpr: String, contextTableName: String?): TableWithColumnOrValue{
    if(!columnExpr.contains(".")){
        checkNotNull(contextTableName){
            "无法解析${columnExpr}中的表名"
        }
        return TableWithColumnOrValue(lowerTableName = contextTableName, lowerColumn = columnExpr.lowercase())
    }

    val parts = columnExpr.split(".")
    require(parts.size == 2) {
        "表字段格式不正确: $columnExpr，应为 表名.列名 格式"
    }
    val tableName = requireNotBlank(parts[0]).let{
        if(it == "$"){
            requireNotBlank(contextTableName)
        }else {
            it
        }
    }
    val columnName = requireNotBlank(parts[1])

    return TableWithColumnOrValue(lowerTableName = tableName, lowerColumn = columnName.lowercase())
}



