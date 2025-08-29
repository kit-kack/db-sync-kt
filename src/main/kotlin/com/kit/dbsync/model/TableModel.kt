// Created by kitkack on 2025/7/4.
package com.kit.dbsync.model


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
    val columnTypeLookupMap : Map<String, String> by lazy {
        this.columnList.associate {
            it.columnName to it.humanReadableColumnType
        }
    }
}

/**
 * 一行数据(对应一个实体)
 */

class Row(val _tableRef: Table) : HashMap<String, Any?>() {
}