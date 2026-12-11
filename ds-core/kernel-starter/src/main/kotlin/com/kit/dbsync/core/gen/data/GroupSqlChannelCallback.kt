// Created by kitkack on 2026/9/8.
package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.action.DiffContext
import com.kit.dbsync.core.action.SqlChannel
import com.kit.dbsync.core.action.SqlChannelCallback
import com.kit.dbsync.core.action.SqlChannelCallbackChain
import com.kit.dbsync.core.config.rule.impl.GroupRule
import com.kit.dbsync.core.config.rule.impl.RelationRule
import com.kit.dbsync.core.gen.data.loader.DataLoader
import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.paramCast
import com.kit.dbsync.core.utils.NonRepeatCloseSupport
import com.kit.dbsync.core.utils.ValueEqualsHelper
import org.mapdb.DBMaker
import org.mapdb.Serializer
import java.util.*

class GroupSqlChannelCallback(
    diffContext: DiffContext,
    dataCount: Long,
    private val devDataLoader: DataLoader
) : SqlChannelCallback, NonRepeatCloseSupport() {

    private val result = resolveGroupRule(diffContext)
    private val isTreeTable = result.first
    private val groupElementMap = result.second

    /**
     * 是否需要按分组处理：只有配置了 GroupRule / RelationRule（groupElementMap 非空）才开启。
     * 若此处取反，无分组规则的表也会进入 handleGroup，分组列为空时会生成无条件 delete 语句。
     */
    private val hasGroupRule = groupElementMap.isNotEmpty()


    override fun doCollect(
        chain: SqlChannelCallbackChain,
        sqlType: SqlType<*>,
        params: Any?
    ) {
        if (hasGroupRule) {
            when (sqlType) {
                SqlType.INSERT -> {
                    if (!handleGroup(chain, sqlType.paramCast(params))) {
                        chain.doCollect(sqlType, params)
                    }
                }

                SqlType.InternalSqlTypes.INSERT_GROUP -> {
                    val list = sqlType.paramCast(params)
                    val nonGroupList = list.filter { !handleGroup(chain, it) }
                    if (nonGroupList.isNotEmpty()) {
                        // 未分组的数据继续输出
                        chain.collect(sqlType, nonGroupList)
                    }
                }

                SqlType.DELETE -> {
                    if (!handleGroup(chain, sqlType.paramCast(params).first)) {
                        chain.doCollect(sqlType, params)
                    }
                }

                SqlType.InternalSqlTypes.DELETE_GROUP -> {
                    val (list, keys) = sqlType.paramCast(params)
                    val nonGroupList = list.filter { !handleGroup(chain, it) }
                    if (nonGroupList.isNotEmpty()) {
                        // 未分组的数据继续输出
                        chain.collect(sqlType, nonGroupList to keys)
                    }
                }

                else -> chain.doCollect(sqlType, params)
            }
            return
        }
        chain.doCollect(sqlType, params)
    }


    private val db =
        if (dataCount > 10000) DBMaker.tempFileDB().fileChannelEnable().make() else DBMaker.memoryDB().make()
    private val map = db.hashSet("xxxx", Serializer.STRING).create()


    override fun doClose() {
        this.db.close()
    }


    private fun handleGroup(chain: SqlChannel, row: TableRow): Boolean {
        val groupDataKey = this.generateGroupDataKey(row) ?: return false
        val first = map.add(groupDataKey)
        if (!first) {
            return true
        }
        val groupColumns = groupElementMap.keys
        // 生成删除分组数据
        chain.collect(SqlType.DELETE, row to groupColumns)
        // 生成组内insert语句
        devDataLoader.withFilter(groupColumns, row)
            .use { groupDataLoader ->
                groupDataLoader.fetch().forEach {
                    chain.collect(SqlType.INSERT, it)
                }
            }
        return true
    }


    /**
     * 生成分组key
     */
    private fun generateGroupDataKey(row: Row): String? {
        val sj = StringJoiner("||")
        for ((key, value) in groupElementMap) {
            if (value == PLACEHOLDER || value is SelfColumn) {
                sj.add("[${key}=${row[key]}]")
            } else {
                // 需要判断值是否匹配
                if (!ValueEqualsHelper.canEquals(row[key], value)) {
                    // 若未匹配，则无法成组
                    return null
                }
                sj.add("[${key}=${row[key]}]")
            }
        }
        return sj.toString()
    }
}


private val PLACEHOLDER = object {}
typealias ColumnGroupElementMap = Map<String, Any?>  // column -> value or <placeholder>

private class SelfColumn(val columnName: String)

/**
 * 获取所有分组规则
 */
private fun resolveGroupRule(
    diffContext: DiffContext
): Pair<Boolean, ColumnGroupElementMap> {
    // 查询所有规则
    val groupRuleList = diffContext.tableRuleSupplier.supplyRules(GroupRule::class)
    val relationRuleList = diffContext.tableRuleSupplier.supplyRules(RelationRule::class)
    val rules = groupRuleList + relationRuleList
    if (rules.isEmpty()) {
        return false to emptyMap()
    }
    check(rules.size == 1) {
        "一张表同时只能有一个GroupRule或RelationRule,且二者不能同时存在"
    }
    val rule = rules.first()
    val map = mutableMapOf<String, Any?>()
    var isTreeTableRule = false
    when (rule) {
        is GroupRule -> {
            rule.lowercaseColumns.forEach {
                map[it] = PLACEHOLDER
            }
        }

        is RelationRule -> {
            isTreeTableRule = rule.lowerTargetTableName == rule.lowerTableName
            rule.lowerColumnRelationMap.entries.forEach { (lowerColumnName, tableColumnRela) ->
                // 无关联字段时为关联值
                map[lowerColumnName] = when (tableColumnRela.lowerLinkColumn != null) {
                    false -> tableColumnRela.linkValue
                    isTreeTableRule -> SelfColumn(tableColumnRela.lowerLinkColumn!!)
                    else -> PLACEHOLDER
                }
            }
        }
    }
    return isTreeTableRule to map
}