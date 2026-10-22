// Created by kitkack on 2025/7/4.
package com.kit.dbsync.core.model

import com.fasterxml.jackson.annotation.JsonIgnore
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.utils.AttrHolder
import com.kit.dbsync.core.utils.Lookup


/**
 * 表字段类型
 */
class TableColumnType(
    val name: String,
    /**
     * 精度即字段长度，适用于 char decimal
     */
    var precision: Int,
    /**
     * 小数位数，适用于 decimal以及timestamp
     */
    var scale: Int,
    /**
     *  字段真实长度
     */
    var charOctetLength: Int,
    /**
     * 实际类型
     */
    var realType: String? = null,
    val isAutoIncrement: Boolean = false,

    ) {
    /**
     * human-readable column type
     */
    var lowerHumanReadableType: String? = NOT_SUPPORT

    companion object Constants {
        val TEXT_TYPE = TableColumnType("text", 0, 0, 0)

        val NOT_SUPPORT: String? = null
    }


    fun getSafeLowerHumanReadableType(): String {
        checkNotNull(lowerHumanReadableType) {
            "当前dialect不支持处理SQL类型: $name"
        }
        return lowerHumanReadableType!!
    }
}


/**
 * 生成列类型
 */
enum class GeneratedColumnType {
    VIRTUAL,    // 虚拟型 - 不存储，查询时计算
    STORED,     // 存储型 - 存储在表中，更新时计算
    NONE        // 非生成列
}

/**
 * 表字段信息
 * @param columnName 字段名
 * @param columnType 字段类型
 * @param remarks 备注
 * @param defaultEl 默认值
 * @param nonNull 是否非空
 * @param expr 如果为生成列，则为表达式
 * @param isAutoIncrement 是否自增
 * @param generatedColumnType 生成列类型
 *
 */
class TableColumn(
    val tableName: String,
    val columnName: String,
    val columnType: TableColumnType,
    val nonNull: Boolean,
    val defaultEl: String?,
    val remarks: String?,
    val expr: QuoteStr?,
    val isAutoIncrement: Boolean,
    val generatedColumnType: GeneratedColumnType = GeneratedColumnType.NONE,
) {

    override fun toString(): String {
        return "TableColumn($columnName,${columnType.lowerHumanReadableType ?: columnType.name}, $remarks)"
    }

    fun isDiff(other: TableColumn): Boolean {
        return this.nonNull != other.nonNull
                || this.defaultEl != other.defaultEl
                || this.remarks != other.remarks
                || this.expr != other.expr
                || this.isAutoIncrement != other.isAutoIncrement
                || this.generatedColumnType != other.generatedColumnType
                || this.columnType.lowerHumanReadableType != other.columnType.lowerHumanReadableType
    }
}

class TableIndex(
    val tableName: String,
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
    val columnOrElList: List<QuoteStr>,
) {
    val attrs = AttrHolder<TableIndex>()

    /**
     * 主键索引名称不比较，统一为PRIMARY
     */
    val internalCompareIndexName: String =
        if (this.isType(IndexType.PRIMARY)) {
            IndexType.PRIMARY.keyword
        } else {
            this.indexName
        }

    /**
     * 索引差异判断
     * @param ignoreColumnCase 是否忽略索引字段的大小写差异
     */
    fun isDiff(other: TableIndex, ignoreColumnCase: Boolean = false): Boolean {
        return this.internalCompareIndexName != other.internalCompareIndexName
                || this.type.keyword != other.type.keyword
                || !columnOrElListEquals(this.columnOrElList, other.columnOrElList, ignoreColumnCase)
                || this.attrs != other.attrs
    }

    override fun equals(other: Any?): Boolean {
        return when (other) {
            is TableIndex -> !isDiff(other)
            else -> false
        }
    }

    override fun hashCode(): Int {
        var result = this.internalCompareIndexName.hashCode()
        result = 31 * result + type.keyword.hashCode()
        result = 31 * result + columnOrElList.hashCode()
        result = 31 * result + attrs.hashCode()
        return result
    }

    companion object {
        /**
         * 过滤条件
         */
        val COMMON_FILTER_CONDITION = Lookup<TableIndex, QuoteStr>("索引过滤条件")

        /**
         * 索引备注
         */
        val COMMON_REMARKS = Lookup<TableIndex, String>("索引备注")

        /**
         * 是否包含表达式
         */
        val COMMON_HAS_EXPRESSION = Lookup<TableIndex, Boolean>("索引表达式")

        /**
         * 是否自动生成，例如 没有手工指定而是自动生成的索引名称
         */
        val COMMON_IS_GENERATED = Lookup<TableIndex, Boolean>("是否自动生成")

        /**
         * mysql:是否为前缀索引
         */
        val MYSQL_IS_PREFIX = Lookup<TableIndex, Boolean>("前缀索引")

        /**
         * pg with(...)参数
         */
        val PG_WITH_PARAMS = Lookup<TableIndex, QuoteStr>("WITH参数")

        /**
         * pg 字段比较参数
         */
        val PG_HAS_OPS = Lookup<TableIndex, Boolean>("字段比较参数")

        /**
         * oracle尾部指定索引参数
         */
        val ORACLE_SUFFIX_PARAMS = Lookup<TableIndex, QuoteStr>("索引参数")
    }


    fun checkSupport(lookups: List<Lookup<TableIndex, *>>, dialectName: String) {
        check(this.type.supportDialect.isEmpty() || this.type.supportDialect.contains(dialectName.lowercase())) {
            "当前dialect不支持索引类型: ${this.type.keyword} (${indexName})"
        }
        this.attrs.attrs.keys.forEach { lookup ->
            check(lookups.indexOfFirst { it.key == lookup } >= 0) {
                "当前dialect不支持索引属性: $lookup (${indexName})"
            }
        }
    }

    fun isType(indexType: IndexType): Boolean {
        return this.type.keyword == indexType.keyword
    }

    fun joinColumnOrElList(sqlGenerator: SqlGenerator, separator: String = ", "): String {
        return this.columnOrElList.joinToString(separator) {
            it.buildStr(sqlGenerator)
        }
    }
}

class LiteTable(
    val tableName: String,
    val tableComment: String?
)

/**
 * 表信息
 * @param tableName 表名
 * @param tableComment 表注释
 * @param columnList 字段列表
 * @param primaryKeys 主键列表
 */
class Table(
    val schemaName: String?,
    val tableName: String,
    val tableComment: String?,
    val columnList: List<TableColumn>,
    val primaryKeys: List<String>,
    val indexList: List<TableIndex>,
    val foreignKeyList: List<TableForeignKey> = emptyList(),
) {

    @get:JsonIgnore
    internal val lowerColumnTypeLookupMap: Map<String, TableColumnType> by lazy {
        this.columnList.associate {
            it.columnName.lowercase() to it.columnType
        }
    }

    /**
     * 小写列名到原始列名的映射表。
     * 因方言实现位于独立的 Gradle 模块中，放宽为 public 以支持跨模块访问。
     */
    @get:JsonIgnore
    val lowerColumnNameLookupMap: Map<String, String> by lazy {
        this.columnList.associate {
            it.columnName.lowercase() to it.columnName
        }
    }

    fun assertColumnExist(columnName: String) {
        check(this.lowerColumnNameLookupMap.containsKey(columnName.lowercase())) {
            "表${this.tableName}中不存在字段${columnName}"
        }
    }


    fun getOriginColumnName(lowerColumnName: String): String {
        return this.lowerColumnNameLookupMap[lowerColumnName]!!
    }
}

/**
 * 比较索引字段列表；[ignoreCase] 为 true 时忽略字段名大小写（前缀、排序、表达式内容等其余部分仍按原样比较）
 */
private fun columnOrElListEquals(
    left: List<QuoteStr>,
    right: List<QuoteStr>,
    ignoreCase: Boolean
): Boolean {
    if (left == right) {
        return true
    }
    if (!ignoreCase || left.size != right.size) {
        return false
    }
    return left.indices.all { index ->
        left[index].buildStrWithoutQuote().equals(right[index].buildStrWithoutQuote(), ignoreCase = true)
    }
}