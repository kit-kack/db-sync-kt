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
    internal val lowerColumnTypeLookupMap : Map<String, String> by lazy {
        this.columnList.associate {
            it.columnName.lowercase() to it.humanReadableColumnType
        }
    }
    internal val lowerLogicPrimaryKeys = mutableSetOf<String>()

    internal val lowerColumnNameLookupMap: Map<String, String> by lazy {
        this.columnList.associate {
            it.columnName.lowercase() to it.columnName
        }
    }

    fun assertColumnExist(columnName: String) {
        check(this.lowerColumnNameLookupMap.containsKey(columnName.lowercase())){
            "表${this.tableName}中不存在字段${columnName}"
        }
    }


    fun getOriginColumnName(lowerColumnName: String): String{
        return this.lowerColumnNameLookupMap[lowerColumnName]!!
    }


    fun getOriginColumnNameList(columnNameList: Collection<String>): Collection<String>{
        return columnNameList.map {
            this.getOriginColumnName(it)
        }.toSet()
    }
}
