// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.rule.impl.GroupRule
import com.kit.dbsync.core.config.rule.impl.RelationRule
import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.utils.ifNotEmpty
import java.util.function.Consumer

class TableGroupElSpec(
    val isValue: Boolean,
    val value: String? = null
)

typealias ColumnGroupElementMap = Map<String, TableGroupElSpec>  // column -> (isValue, value)


/**
 * 处理变动的分组数据
 */
internal fun handleGroupDataOverride(
    configFlyweight: ConfigFlyweight,
    toInsertMap: MutableMap<String, TableRow>,
    toDeleteList: MutableList<TableRow>,
    devTable: Table,
    devTableRowMap: Map<String, TableRow>,
    chain: Chain
){
    if(toInsertMap.isEmpty() && toDeleteList.isEmpty()){
        return
    }
    // 查询所有可用规则
    val rules = findAllGroupRules(configFlyweight,devTable.tableName)
    if(rules.isEmpty()){
        return
    }

    val changedDataGroup = mutableMapOf<String, List<Pair<String, Any?>>>()

    rules.forEach { rule ->
        val entries = rule.value.entries.toList()

        val doFillGroupData = Consumer<TableRow> { item ->
            val groupElements = mutableListOf<Pair<String,Any?>>()
            entries.forEach { (lowerColumn, spec) ->
                if(spec.isValue){
                    groupElements.add(lowerColumn to spec.value)
                } else {
                    groupElements.add(lowerColumn to item[lowerColumn])
                }
            }
            val lookupKey = generateLookupKey(groupElements)
            if(!changedDataGroup.containsKey(lookupKey)){
                changedDataGroup[lookupKey] = groupElements
            }
        }

        toInsertMap.values.forEach { item ->
            doFillGroupData.accept(item)
        }

        toDeleteList.forEach { item ->
            doFillGroupData.accept(item)
        }
    }

    val changedDataGroupList = changedDataGroup.values
    val toInsertInGroupMap = mutableMapOf<String, TableRow>()
    // 遍历处理,将对应组的数据添加到toInsertMap中
    devTableRowMap.forEach { (lookupKey, devRow) ->
        // 判断是否属于某个组
        val isInGroup = changedDataGroupList.any {
            isInGroup(devRow, it)
        }
        // 需要注意的是devRowMap不存在待删除的数据，因为待删除的数据为最终剩余的testRowMap中的数据
        if(isInGroup){
            toInsertMap.remove(lookupKey)
            toInsertInGroupMap[lookupKey] = devRow
        }
    }

    // 只要testRow在某个组中，就可以不重复生成delete语句
    toDeleteList.removeIf { testRow ->
        changedDataGroupList.any {
            isInGroup(testRow, it)
        }
    }

    // 将changedDataGroupList转换为List<Row>
    val groupDeleteTableRowList = changedDataGroupList.map {
        TableRow(devTable).apply {
            putAll(it)
        }
    }.groupBy {
        it.keys.joinToString("@")
    }

    // 生成删除分组数据
    groupDeleteTableRowList.values.map {
        chain.collect(SqlType.BATCH_DELETE_GROUP,it)
    }
    // 生成组内insert语句
    toInsertInGroupMap.values.ifNotEmpty {
        chain.collect(SqlType.BATCH_INSERT_WITHOUT_DELETE, it)
    }
}

private fun isInGroup(tableRow: TableRow, groupElements: List<Pair<String,Any?>>): Boolean{
    groupElements.forEach { (column, value) ->
        if(tableRow[column] != value){
            return false
        }
    }
    return true
}

/**
 * 生成分组key
 */
private fun generateLookupKey(groupElements: List<Pair<String,Any?>>): String{
    return groupElements.joinToString(separator = "||"){
        "[${it.first}=${it.second}]"
    }
}

/**
 * 获取所有分组规则
 */
private fun findAllGroupRules(configFlyweight: ConfigFlyweight,tableName: String): Map<String, ColumnGroupElementMap> {
    // 查询所有规则
    val rules = configFlyweight.ruleResolver.getAllMatchRule(tableName, GroupRule::class, RelationRule::class)
    if(rules.isEmpty()){
        return emptyMap()
    }
    val finalGroupRules = mutableMapOf<String, ColumnGroupElementMap>()
    rules.forEach { rule ->
        val map = mutableMapOf<String, TableGroupElSpec>()
        if(rule is GroupRule){
            rule.lowercaseColumns.forEach {
                map[it] = TableGroupElSpec(isValue = false)
            }
        } else if(rule is RelationRule){
            rule.lowerColumnRelationMap.entries.forEach { (lowerColumnName, tableColumnRela) ->
                // 无关联字段时为关联值
                map[lowerColumnName] = TableGroupElSpec(
                    isValue = tableColumnRela.lowerLinkColumn == null,
                    value = tableColumnRela.linkValue
                )
            }
        }

        if(map.isNotEmpty()){
            // 判断是否已是某个规则的真子集，是则跳过
            val currentColumnSet = map.keys
            val iterator = finalGroupRules.entries.iterator()
            var add = true
            while(iterator.hasNext()){
                val existColumnMap = iterator.next().value
                val existColumnSet = existColumnMap.keys

                // 当前规则 是 遍历规则 的真子集 时， 遍历规则被移除
                if(existColumnSet.containsAll(existColumnSet) && existColumnSet.size > currentColumnSet.size){
                    // 移除
                    iterator.remove()
                    continue
                }

                // 遍历规则 是 当前规则 的真子集 时， 当前规则不使用
                if(currentColumnSet.containsAll(existColumnSet) && currentColumnSet.size > existColumnSet.size){
                    // 不使用
                    add = false
                }
            }

            if(add){
                // 最终才添加，保证不重复生成类似的规则sql语句
                finalGroupRules[rule.ruleId] = map
            }
        }
    }
    return finalGroupRules
}