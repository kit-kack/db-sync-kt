// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.rule.impl.IgnoreRule
import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.getColumnValue
import com.kit.dbsync.core.gen.result.getSqlGenerator
import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.utils.ifNotEmpty
import org.springframework.util.Assert

/**
 * 内部全量覆盖
 */
internal fun internalFullDataOverride(configFlyweight: ConfigFlyweight, tableName: String): Chain{
    val sqlTemplate = configFlyweight.sqlTemplate
    val chain = Chain(tableName)
    // 2-1.先清空表数据
    chain.collect(SqlType.TRUNCATE)
    // 2-2.插入所有数据
    chain.collect(SqlType.BATCH_INSERT_WITHOUT_DELETE,sqlTemplate.queryTableData(Env.DEV,tableName))
    return chain
}


/**
 * 内部数据diff实现
 */
internal fun internalManualDiffDataOverride(configFlyweight: ConfigFlyweight, table: Table, devData: List<Row>, testData: List<Row>, isOnlyUpdateDiffValue: Boolean): Chain{
    // 生成sql工具
    val chain = Chain(table.tableName)
    val sqlGenerator = configFlyweight.getSqlGenerator(table)
    // 数据分组
    val devRowMap = convertToRowMapByPrimaryKeys(table,devData,sqlGenerator)
    val testRowMap = convertToRowMapByPrimaryKeys(table,testData,sqlGenerator)

    val toInsertMap = mutableMapOf<String, Row>()
    val toUpdateList = mutableListOf<Row>()

    val ignoreRuleList = configFlyweight.ruleResolver.getMatchRules(table.tableName,IgnoreRule::class)


    // 开始diff
    devRowMap.forEach { (lookupKey,devRow) ->
        val testRow = testRowMap.remove(lookupKey)
        // 判断是否忽略跳过比较一行数据
        if(!isIgnoreRow(devRow,ignoreRuleList)){
            if(testRow == null){
                // 测试环境没有这条数据，需要插入
                toInsertMap[lookupKey] = devRow
            }else{
                // 需要对两条数据进行对比
                if(isOnlyUpdateDiffValue){
                    diffRow(devRow,testRow,table,configFlyweight.lowerIgnoreDiffColumns)?.let {
                        toUpdateList.add(it)
                    }
                }else{
                    // TODO:直接比较row(Map)
                    if(devRow != testRow){
                        toInsertMap[lookupKey] = devRow
                    }
                }
            }
        }
    }

    // testMap剩余的数据都将是需要删除的数据
    val toDeleteList = testRowMap.values.filter {
        !isIgnoreRow(it,ignoreRuleList)
    }.toMutableList()
    // 处理分组数据
    handleGroupDataOverride(configFlyweight,toInsertMap,toDeleteList,table,devRowMap,chain)

    // 1.delete
    toDeleteList.ifNotEmpty {
        chain.collect(SqlType.BATCH_DELETE,it)
    }

    // 2.update
    toUpdateList.ifNotEmpty {
        chain.collect(
            if(isOnlyUpdateDiffValue) SqlType.BATCH_UPDATE_DIFF else SqlType.BATCH_UPDATE_ALL,
            it
        )
    }
    // 3.insert
    toInsertMap.values.ifNotEmpty {
        chain.collect(SqlType.BATCH_INSERT,it)
    }
    return chain
}


/**
 * 将数据按主键进行分组
 */
private fun convertToRowMapByPrimaryKeys(table: Table, data: List<Row>, sqlGenerator: SqlGenerator): MutableMap<String, Row> {
    val primaryKeys = table.logicPrimaryKeys.also {
        Assert.notEmpty(it,"表${table.tableName}没有配置主键，无法进行数据对比（推荐使用全覆盖方式更新数据，或者在配置文件指定主键）")
    }
    return data.associateBy { row ->
        primaryKeys.joinToString(Char.MAX_VALUE + "") {
            sqlGenerator.getColumnValue(row,it)
        }
    }.toMutableMap()
}

/**
 * 是否忽略行
 */
private fun isIgnoreRow(row: Row,ignoreRuleList: List<IgnoreRule>): Boolean{
    if(ignoreRuleList.isEmpty()){
        return false
    }
    ignoreRuleList.forEach {
        if(row.computeElResultAsTrue(it.condition)){
            return true
        }
    }
    return false
}

/**
 * 对比两条数据，返回差异值组成的行，如果返回null则表示两条数据完全一致
 */
private fun diffRow(devRow: Row, testRow: Row,devTable: Table,lowerIgnoreDiffColumns: Collection<String>): Row?{
    val row = Row(devTable,devRow)
    devRow.forEach { (column,devValue) ->
        val testValue = testRow.getValue(column)
        if(devValue != testValue){
            row[column] = devValue
        }
    }
    if(row.isEmpty()){
        return null
    }
    // 如果全是一些不需要重点更新字段（例如更新时间），可以跳过
    val isAllCanBeIgnoredColumns = row.keys.all {
        // 行数据的字段都是返回小写，所以下面不用转小写
        lowerIgnoreDiffColumns.contains(it)
    }
    if(isAllCanBeIgnoredColumns){
        return null
    }

    // 补充主键数据
    devTable.logicPrimaryKeys.forEach {
        val lowerKey = it.lowercase()
        row[lowerKey] = devRow.getValue(lowerKey)
    }
    return row
}
