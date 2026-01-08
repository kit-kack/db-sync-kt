// Created by kitkack on 2025/7/4.
package com.kit.dbsync.core.model


/**
 * 表字段类型
 */
class TableColumnType(
    val name: String,
    val nonNull: Boolean,
    /**
     * 字段长度，适用于 char decimal
     */
    val columnSize: Int,
    /**
     * 小数位数，适用于 decimal以及timestamp
     */
    val scale: Int,


){
    /**
     * human-readable column type
     */
    var humanReadableType: String? = NOT_SUPPORT

    companion object Constants {
        val TEXT_TYPE = TableColumnType("text",false,0,0)

        val NOT_SUPPORT: String? = null
    }


    fun getSafeHumanReadableType(): String {
        checkNotNull(humanReadableType){
            "当前dialect不支持处理SQL类型: $name"
        }
        return humanReadableType!!
    }
}



/**
 * 表字段信息
 * @param columnName 字段名
 * @param columnType 字段类型
 * @param remarks 备注
 */
class TableColumn(val columnName: String, val columnType: TableColumnType, val remarks: String?){

    override fun toString(): String {
        return "TableColumn($columnName,${columnType.humanReadableType ?: columnType.name}, $remarks)"
    }
}

class TableIndex(
    /**
     * 索引名
     */
    val indexName: String,
    /**
     * 索引类型
     */
    val type: IndexType,
    /**
     * 列（可能是列名，也有可能是表达式）
     */
    val columnOrElList: List<String>,
    /**
     * 过滤条件
     */
    val filterCondition: String?,
    /**
     * 备注
     */
    val remarks: String?
)

/**
 * 表信息
 * @param tableName 表名
 * @param tableComment 表注释
 * @param columnList 字段列表
 * @param primaryKeys 主键列表
 */
class Table(val tableName: String,val tableComment: String?, val columnList: List<TableColumn>,val primaryKeys: MutableSet<String>){
    val indexList: MutableList<TableIndex> = mutableListOf()
    internal val lowerColumnTypeLookupMap : Map<String, TableColumnType> by lazy {
        this.columnList.associate {
            it.columnName.lowercase() to it.columnType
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
}
