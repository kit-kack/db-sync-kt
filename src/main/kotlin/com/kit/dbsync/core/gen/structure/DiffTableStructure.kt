// Created by kitkack on 2025/7/6.
package com.kit.dbsync.core.gen.structure


import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.event.SqlGenEvent
import com.kit.dbsync.core.gen.result.SqlResult
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.getSqlGenerator
import com.kit.dbsync.core.model.TableColumn


/**
 * 对比表结构差异生成ddl语句
 */
internal fun SqlTemplate.diffTableStructure(tableName: String): List<SqlResult> {
    val devTable = requireNotNull(this.viewTable(Env.DEV,tableName)){
        "开发库不存在${tableName}表，无法进行后续操作!"
    }
    val testTable = this.viewTable(Env.TEST,tableName).also {
        if(it == null){
            this.configFlyweight.triggerEvent(LogEvent("[${this.configFlyweight.profile}] 测试环境不存在${tableName}表，请手动创建!"))
            return emptyList()
        }
    }!!
    val result = mutableListOf<SqlResult>()
    val sqlGenerator = this.configFlyweight.getSqlGenerator(devTable)
    // 1.对比表注释
    if(devTable.tableComment != testTable.tableComment && !devTable.tableComment.isNullOrBlank()){
        result.add(SqlResult(SqlType.MODIFY_TABLE_COMMENT,devTable.tableComment))
    }

    // 2.对比表字段
    // 获取测试环境所有的字段
    val testColumnMap = convertColumnListToMap(testTable.columnList)
    // 遍历开发环境的所有字段
    devTable.columnList.forEach {
        val testTableColumn = testColumnMap.remove(it.columnName)

        if(testTableColumn == null){
            // 测试环境没有该字段，需要新增字段
            result.add(sqlGenerator.genSql(SqlType.ADD_COLUMN, it))
        }else if(testTableColumn.humanReadableColumnType != it.humanReadableColumnType){
            // 字段类型不一致，需要修改字段类型
            result.add(sqlGenerator.genSql(SqlType.MODIFY_COLUMN, it))
        }
    }

    // testColumnMap剩余的字段在 开发环境中没有，所以需要进行删除
    testColumnMap.values.forEach {
        // 删除字段
        result.add(sqlGenerator.genSql(SqlType.DROP_COLUMN, it))
    }

    // 触发事件
    if(result.isNotEmpty()){
        this.configFlyweight.triggerEvent(SqlGenEvent(tableName,result))
    }
    return result
}

/**
 * 将字段列表转换为map
 */
private fun convertColumnListToMap(columnList: List<TableColumn>): MutableMap<String, TableColumn> {
    return columnList.associateByTo(mutableMapOf()) {
        it.columnName
    }
}