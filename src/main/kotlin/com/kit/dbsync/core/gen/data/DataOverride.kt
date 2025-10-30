// Created by kitkack on 2025/7/6.
package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.impl.IgnoreRule
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.event.SqlGenEvent
import com.kit.dbsync.core.gen.result.*
import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.utils.ifNotEmpty
import org.springframework.util.Assert

/**
 * 全表数据覆盖
 */
internal fun SqlTemplate.fullDataOverride(tableName: String): List<SqlResult>{
    val result = mutableListOf<SqlResult>()
    // 1.先进行表结构差异处理
//    result.addAll(this.diffTableStructure(tableName))
    // 2.进行全表数据覆盖
    val devTable = this.viewDevTable(tableName)
    val sqlGenerator = this.configFlyweight.getSqlGenerator(devTable)
    // 2-1.先清空表数据
    result.add(sqlGenerator.genSql(SqlType.TRUNCATE))
    // 2-2.插入所有数据
    result.add(sqlGenerator.genSql(
        SqlType.BATCH_INSERT_WITHOUT_DELETE,
        this.queryTableData(Env.DEV,tableName)
    ))
    // 触发事件
    if(result.isNotEmpty()){
        this.configFlyweight.triggerEvent(SqlGenEvent(tableName,result))
    }
    return result
}

/**
 * 差异数据覆盖
 * @param isOnlyUpdateDiffValue 是否只更新差异值
 */
internal fun SqlTemplate.diffDataOverride(tableName: String, isOnlyUpdateDiffValue: Boolean): List<SqlResult>{
    val devTable = this.viewDevTable(tableName)
    // 0.先获取测试环境表,当不存在进行全表数据覆盖
    this.viewTable(Env.TEST,tableName) ?: return this.fullDataOverride(tableName)
    val result = mutableListOf<SqlResult>()
    // 生成sql工具
    val sqlGenerator = this.configFlyweight.getSqlGenerator(devTable)
    // 查询开发、测试环境所有数据
    val devRowMap = this.queryRowMapByPrimaryKey(Env.DEV,devTable,sqlGenerator)
    val testRowMap = this.queryRowMapByPrimaryKey(Env.TEST,devTable,sqlGenerator)

    val toInsertMap = mutableMapOf<String, Row>()
    val toUpdateList = mutableListOf<Row>()

    val ignoreRuleList = this.configFlyweight.ruleResolver.getMatchRules(tableName,IgnoreRule::class)

    // 开始diff
    devRowMap.forEach { (lookupKey,devRow) ->
        val testRow = testRowMap.remove(lookupKey)
        // 判断是否需要忽略
        if(!isIgnoreRow(devRow,ignoreRuleList)){
            if(testRow == null){
                // 测试环境没有这条数据，需要插入
                toInsertMap[lookupKey] = devRow
            }else{
                // 需要对两条数据进行对比
                if(isOnlyUpdateDiffValue){
                    this.configFlyweight.diffRow(devRow,testRow,devTable)?.let {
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
    val groupSqlResult = handleGroupDataOverride(toInsertMap, toDeleteList, devTable,devRowMap,sqlGenerator)

    // 1.delete
    groupSqlResult.ifNotEmpty {
        result.addAll(it)
    }
    toDeleteList.ifNotEmpty {
        result.add(sqlGenerator.genSql(SqlType.BATCH_DELETE,it))
    }

    // 2.update
    toUpdateList.ifNotEmpty {
        result.add(sqlGenerator.genSql(
            if(isOnlyUpdateDiffValue) SqlType.BATCH_UPDATE_DIFF else SqlType.BATCH_UPDATE_ALL,
            it
        ))
    }
    // 3.insert
    toInsertMap.values.ifNotEmpty {
        result.add(sqlGenerator.genSql(SqlType.BATCH_INSERT,it))
    }

    // 触发事件
    if(result.isNotEmpty()){
        this.configFlyweight.triggerEvent(SqlGenEvent(tableName,result))
    }
    return result
}

private fun isIgnoreRow(row: Row,ignoreRuleList: List<IgnoreRule>): Boolean{
    if(ignoreRuleList.isEmpty()){
        return false
    }
    ignoreRuleList.forEach {
        val rowValue = row.getValue(it.columnName)
        if(it.ignoreValueList.contains(rowValue)){
            return true
        }
    }
    return false
}

/**
 * 对比两条数据，返回差异值组成的行，如果返回null则表示两条数据完全一致
 */
private fun ConfigFlyweight.diffRow(devRow: Row, testRow: Row,devTable: Table): Row?{
    val row = Row(devTable)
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
        this.ignoreDiffColumns.contains(it)
    }
    if(isAllCanBeIgnoredColumns){
        return null
    }

    // 补充主键数据
    devTable.primaryKeys.forEach {
        row[it] = devRow.getValue(it)
    }
    return row
}

/**
 * 查询表数据，并按照主键进行分组
 */
private fun SqlTemplate.queryRowMapByPrimaryKey(env: Env,table: Table,sqlGenerator: SqlGenerator): MutableMap<String,Row>{
    val primaryKeys = table.primaryKeys.also {
        Assert.notEmpty(it,"表${table.tableName}没有配置主键，无法进行数据对比（推荐使用全覆盖方式更新数据，或者在配置文件指定主键）")
    }
    return this.queryTableData(env,table.tableName).associateBy { row ->
        primaryKeys.joinToString(Char.MAX_VALUE + "") {
            sqlGenerator.getColumnValue(row,it)
        }
    }.toMutableMap()
}
