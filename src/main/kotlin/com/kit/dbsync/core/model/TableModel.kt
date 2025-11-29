// Created by kitkack on 2025/7/4.
package com.kit.dbsync.core.model

/**
 * 表字段信息
 * @param columnName 字段名
 * @param humanReadableColumnType 类型
 * @param remarks 备注
 */
class TableColumn(val columnName: String, val humanReadableColumnType: String, val remarks: String?)

/**
 * 表信息
 * @param tableName 表名
 * @param tableComment 表注释
 * @param columnList 字段列表
 * @param primaryKeys 主键列表
 */
class Table(val tableName: String,val tableComment: String?, val columnList: List<TableColumn>,val primaryKeys: MutableSet<String>){
    internal val columnTypeLookupMap : Map<String, String> by lazy {
        this.columnList.associate {
            it.columnName to it.humanReadableColumnType
        }
    }
    internal val logicPrimaryKeys = mutableSetOf<String>()

    private val lowerColumnNameLookupSet: Set<String> by lazy {
        this.columnList.map { it.columnName.lowercase() }.toSet()
    }

    fun assertColumnExist(columnName: String) {
        check(this.lowerColumnNameLookupSet.contains(columnName.lowercase())){
            "表${this.tableName}中不存在字段${columnName}"
        }
    }
}
