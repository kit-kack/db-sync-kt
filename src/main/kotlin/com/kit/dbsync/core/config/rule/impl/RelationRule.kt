package com.kit.dbsync.core.config.rule.impl

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.Rule
import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.RuleHelper
import com.kit.dbsync.core.config.rule.RuleName
import com.kit.dbsync.core.config.rule.impl.support.RULE_CONTEXT_DEPEND_TABLE_GRAPH
import com.kit.dbsync.core.config.rule.impl.support.buildDependTableGraph
import com.kit.dbsync.core.utils.requireNotBlank
import org.springframework.core.annotation.Order


val AND_MAGIC_SYMBOLS_REGEX = Regex("(&&)|(and)|(,)", RegexOption.IGNORE_CASE)

val OPERATOR_MAGIC_SYMBOLS_REGEX = Regex("(->)|(<-)|(=)", RegexOption.IGNORE_CASE)



typealias TableColumnOrElseValue = Pair<String,String?>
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
 * ```
 *
 * 注意点：
 *  1. 目前不支持关联自身表
 *  2. 字段关联只能是单向的，不能双向关联
 *
 */
@RuleName(["ref","relation"])
class RelationRule(
    sourceTableName: String,
    val targetTableName: String?,
    val columnRelationMap: Map<String, Pair<Boolean,String?>>,// column(source table) -> (isColumnOrElseValue, column(target table)OrElseValue)
) : Rule(sourceTableName) {


    @Order(100)
    companion object : RuleHelper<RelationRule>(RelationRule::class){
        override fun resolveRule(param: String, mountedTableName: String, context: RuleContext) {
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
                val leftColumn = resolveColumn(leftPart,mountedTableName)


                val rightPart = requireNotBlank(subRule.substring(range.last + 1).trim()){
                    "关联规则表达式：${subRule}右部不能为空"
                }

                // 在等于操作符的情况下右侧为字面值，否则为表字段
                val rightColumnOrElseValue = if(operator == "="){
                    rightPart to null
                }else {
                    resolveColumn(rightPart,mountedTableName)
                }

                if(operator == "<-"){
                    dealingRule.pointTo(rightColumnOrElseValue,leftColumn)
                } else {
                    dealingRule.pointTo(leftColumn,rightColumnOrElseValue)
                }
            }

            context.registerRule(RelationRule(requireNotBlank(dealingRule.sourceTableName),dealingRule.targetTableName,dealingRule.columnRelationMap))
        }


        /**
         * 所有规则解析完成后调用
         */
        override fun afterAllRulesResolved(context: RuleContext) {
            // 建立依赖图
            synchronized(RULE_CONTEXT_DEPEND_TABLE_GRAPH){
                buildDependTableGraph(context)
            }
        }

        private data class DealingRelationRule(
            val sqlTemplate: SqlTemplate,
            var sourceTableName: String? = null,
            var targetTableName: String? = null,
            val columnRelationMap: MutableMap<String, Pair<Boolean,String?>> = mutableMapOf(),
        ) {

            fun pointTo(source: TableColumnOrElseValue, target: TableColumnOrElseValue){
                checkTableColumnOrElseValue(source)
                checkTableColumnOrElseValue(target)
                val tableName = requireNotBlank(source.second)
                // 校验是否存在多个源
                if(sourceTableName == null){
                    sourceTableName = tableName
                }
                check(sourceTableName == tableName){
                    "${friendlyRuleName}关联规则中存在多个源表${sourceTableName}、${tableName}"
                }
                check(!columnRelationMap.containsKey(source.first)){
                    "${tableName}表${friendlyRuleName}关联规则中${source.first}字段存在多个关联条件"
                }

                // 校验是否存在多个target
                if(target.second != null){
                    if(targetTableName == null){
                        targetTableName = target.second
                    }
                    check(targetTableName == target.second){
                        "${friendlyRuleName}关联规则中存在多个目标表${targetTableName}、${target.second}"
                    }
                }

                check(sourceTableName != targetTableName){
                    "${tableName}表${friendlyRuleName}关联规则中不能关联自身表字段"
                }

                columnRelationMap[source.first] = (target.second != null) to target.first
            }


            /**
             * 校验有效性
             */
            private fun checkTableColumnOrElseValue(columnOrElseValue: TableColumnOrElseValue){
                val (columnName, tableName) = columnOrElseValue
                if(tableName == null){
                    // 表达式跳过
                    return
                }
                val table = sqlTemplate.viewDevTable(tableName)
                table.assertColumnExist(columnName)
            }
        }

    }




}

/**
 * 解析表字段，返回 (tableName, columnName)
 */
private fun resolveColumn(columnExpr: String, contextTableName: String?): TableColumnOrElseValue{
    if(!columnExpr.contains(".")){
        checkNotNull(contextTableName){
            "无法解析${columnExpr}中的表名"
        }
        return columnExpr to contextTableName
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

    return columnName to tableName
}



