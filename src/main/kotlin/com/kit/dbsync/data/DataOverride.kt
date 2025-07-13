// Created by kitkack on 2025/7/6.
package com.kit.dbsync.data

import com.kit.dbsync.config.ConfigFlyweight
import com.kit.dbsync.config.Env
import com.kit.dbsync.config.SqlTemplate
import com.kit.dbsync.gen.SqlGenerator
import com.kit.dbsync.gen.SqlResult
import com.kit.dbsync.gen.SqlType
import com.kit.dbsync.gen.getColumnValue
import com.kit.dbsync.log.log
import com.kit.dbsync.model.Row
import com.kit.dbsync.model.Table
import com.kit.dbsync.model.viewTable
import org.springframework.util.Assert
import kotlin.collections.forEach

/**
 * 全表数据覆盖
 */
internal fun SqlTemplate.fullDataOverride(tableName: String): List<SqlResult>{
    val result = mutableListOf<SqlResult>()
    log("开始全表数据覆盖 $tableName")
    // 1.先进行表结构差异处理
//    result.addAll(this.diffTableStructure(tableName))
    // 2.进行全表数据覆盖
    val devTable = requireNotNull(this.viewTable(Env.DEV,tableName))
    val sqlGenerator = this.configFlyweight.sqlGeneratorFactory.build(devTable)
    // 2-1.先清空表数据
    result.add(sqlGenerator.genSql(SqlType.TRUNCATE))
    // 2-2.插入所有数据
    result.add(sqlGenerator.genSql(
        SqlType.BATCH_INSERT,
        this.queryTableData(Env.DEV,tableName)
    ))
    return result
}

/**
 * 差异数据覆盖
 * @param isOnlyUpdateDiffValue 是否只更新差异值
 */
internal fun SqlTemplate.diffDataOverride(tableName: String, isOnlyUpdateDiffValue: Boolean): List<SqlResult>{
    val devTable = requireNotNull(this.viewTable(Env.DEV,tableName))
    // 0.先获取测试环境表,当不存在进行全表数据覆盖
    this.viewTable(Env.TEST,tableName) ?: return this.fullDataOverride(tableName)
    val result = mutableListOf<SqlResult>()
    log("开始对比表数据差异 $tableName")
    // 生成sql工具
    val sqlGenerator = this.configFlyweight.sqlGeneratorFactory.build(devTable)
    // 查询开发、测试环境所有数据
    val devRowMap = this.queryRowMapByPrimaryKey(Env.DEV,devTable,sqlGenerator)
    val testRowMap = this.queryRowMapByPrimaryKey(Env.TEST,devTable,sqlGenerator)

    val toInsertList = mutableListOf<Row>()
    val toUpdateList = mutableListOf<Row>()

    // 开始diff
    devRowMap.forEach { (lookupKey,devRow) ->
        val testRow = testRowMap.remove(lookupKey)
        if(testRow == null){
            // 测试环境没有这条数据，需要插入
            toInsertList.add(devRow)
        }else{
            // 需要对两条数据进行对比
            if(isOnlyUpdateDiffValue){
                this.configFlyweight.diffRow(devRow,testRow,devTable)?.let {
                    toUpdateList.add(it)
                }
            }else{
                // 直接比较row(Map)
                if(devRow != testRow){
                    toInsertList.add(devRow)
                }
            }
        }
    }

    // testMap剩余的数据都将是需要删除的数据
    val toDeleteList = ArrayList(testRowMap.values)


    toInsertList.ifNotEmpty {
        result.add(sqlGenerator.genSql(SqlType.BATCH_INSERT,it))
    }
    toUpdateList.ifNotEmpty {
        result.add(sqlGenerator.genSql(
            if(isOnlyUpdateDiffValue) SqlType.BATCH_UPDATE_DIFF else SqlType.BATCH_UPDATE_ALL,
            it
        ))
    }
    toDeleteList.ifNotEmpty {
        result.add(sqlGenerator.genSql(SqlType.BATCH_DELETE,it))
    }

    return result
}

/**
 * 对比两条数据，返回差异值组成的行，如果返回null则表示两条数据完全一致
 */
private fun ConfigFlyweight.diffRow(devRow: Row, testRow: Row,devTable: Table): Row?{
    val row = mutableMapOf<String,Any?>()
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

/**
 * 如果列表不为空，则执行函数
 */
private inline fun List<Row>.ifNotEmpty(func: (list: List<Row>) -> Unit){
    if(this.isNotEmpty()){
        func(this)
    }
}