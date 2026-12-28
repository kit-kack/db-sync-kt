// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.result.builder

import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.RowImpl
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.getColumnValue
import com.kit.dbsync.core.result.support.OriginSql
import com.kit.dbsync.core.result.support.OriginSqlSupplier
import com.kit.dbsync.core.result.support.SqlLambdaWithRow
import com.kit.dbsync.core.result.support.ValueSupplier
import com.kit.dbsync.core.utils.*
import java.util.*


/**
 * SQL语句位置
 */
enum class Position {
    /**
     * 值
     */
    VALUE,

    /**
     * set赋值
     */
    SET_ASSIGN,

    /**
     * where条件
     */
    WHERE_CONDITION
}

/**
 * 表数据转换为取数源的回调
 */
internal typealias MappingToPosRow = (TableRow, Position) -> Row

abstract class DmlSqlBuilder(sqlGenerator: SqlGenerator) : SqlBuilder(sqlGenerator) {
    protected val lowerColumnContextMap = mutableMapOf<String, MutableMap<Position, Any?>>()
    var mapToPosRow: MappingToPosRow? = null


    fun supplyValue(pos: Position, column: String, value: Any?) {
        this.lowerColumnContextMap.computeIfAbsent(column.lowercase()) {
            mutableMapOf()
        }[pos] = value
    }

    fun supplyValue(pos: Position, column: String, valueSupplier: ValueSupplier) {
        this.lowerColumnContextMap.computeIfAbsent(column.lowercase()) {
            mutableMapOf()
        }[pos] = valueSupplier
    }

    fun supplySql(pos: Position, column: String, originSql: String) {
        this.lowerColumnContextMap.computeIfAbsent(column.lowercase()) {
            mutableMapOf()
        }[pos] = OriginSql(originSql)
    }

    fun supplySql(pos: Position, column: String, originSqlSupplier: OriginSqlSupplier) {
        this.lowerColumnContextMap.computeIfAbsent(column.lowercase()) {
            mutableMapOf()
        }[pos] = originSqlSupplier
    }

    fun supplySql(pos: Position, column: String, originSqlSupplier: SqlLambdaWithRow) {
        this.lowerColumnContextMap.computeIfAbsent(column.lowercase()) {
            mutableMapOf()
        }[pos] = originSqlSupplier
    }


    protected fun mapToPosRowList(
        tableRowList: Collection<TableRow>,
        pos: Position,
        lowerBaseKeys: Collection<String>,
        allowNonExistedKeyAssign: Boolean = true
    ): List<Row> {
        val posRowList = mutableListOf<Row>()
        val lowerExtraKeys = this.getLowerExtraKey(pos)
        tableRowList.forEach { row ->
            posRowList.add(this.computedPosRow(row, pos, lowerBaseKeys, allowNonExistedKeyAssign, lowerExtraKeys))
        }
        return posRowList
    }

    /**
     * tableRow转换为posRow
     */
    protected fun computedPosRow(
        tableRow: TableRow,
        pos: Position,
        lowerBaseKeys: Collection<String>,
        allowNonExistedKeyAssign: Boolean,
        lowerExtraKeys: Collection<String>
    ): Row {
        val posRow = RowImpl()
        val targetRow = if (this.mapToPosRow != null) {
            this.mapToPosRow!!.invoke(tableRow, pos)
        } else {
            tableRow
        }
        // 塞值
        lowerBaseKeys.forEach { key ->
            if (allowNonExistedKeyAssign || targetRow.containsKey(key)) {
                posRow[key] = targetRow[key]
            }
        }
        lowerExtraKeys.forEach { key ->
            val originSql = this.getOriginSql(tableRow, pos, key)
            if (originSql is Some) {
                posRow[key] = originSql.get()
            }
        }
        return posRow
    }

    /**
     * 获取列值
     */
    protected fun getOriginSql(tableRow: TableRow, pos: Position, columnName: String): Option<Any?> {
        val lowerCaseColumnName = columnName.lowercase()

        val contextMap = this.lowerColumnContextMap[lowerCaseColumnName]
        if (contextMap != null && contextMap.containsKey(pos)) {
            val value = when (val context = contextMap[pos]) {
                is SqlLambdaWithRow -> {
                    val operation = SqlOperation(sqlGenerator,OutputType.GENERATE)
                    val sql = resolveContextFromOperation(operation,context.supply(operation,tableRow))?.sql ?: return None
                    OriginSql(sql.toString())
                }
                is OriginSqlSupplier -> OriginSql(context.supply(tableRow))
                is ValueSupplier -> context.supply(tableRow)
                else -> context
            }
            return Some(value)
        }
        return None
    }


    /**
     * 获取列值
     */
    protected fun getColumnValue(row: Map<String, Any?>, lowerColumnName: String): String {
        val columnValue = row[lowerColumnName]
        if (columnValue is OriginSql) {
            return columnValue.originSql
        }
        return sqlGenerator.getColumnValue(row, lowerColumnName)
    }


    /**
     * IN 子句的值列表分批：Oracle 限制单条 SQL 的 IN 列表最多 1000 个表达式（ORA-01795），
     * 其它方言同样按此上限切分，保证生成的脚本可直接执行。
     */
    protected fun <T> chunkInClauseValues(values: List<T>): List<List<T>> =
        values.chunked(MAX_IN_CLAUSE_EXPRESSION_COUNT)

    /**
     * 生成多个column=value,...拼接的字符串
     */
    protected fun computeColumnJoin(
        row: Map<String, Any?>,
        lowerColumnList: Collection<String>,
        joiner: String,
        pos: Position,
        isOnlyIncludeExist: Boolean = false
    ): String {
        val sb = StringJoiner(joiner)
        lowerColumnList.forEach {
            if (!isOnlyIncludeExist || row.containsKey(it)) {
                this.getColumnValue(row, it).apply {
                    sb.add(
                        if (pos == Position.VALUE) this else "${
                            sqlGenerator.transformIfIsKeyword(
                                sqlGenerator.table.getOriginColumnName(
                                    it
                                )
                            )
                        } = $this"
                    )
                }
            }
        }
        return sb.toString()
    }

    /**
     * 获取额外设置的key
     */
    protected fun getLowerExtraKey(pos: Position): MutableSet<String> {
        val extraKeys = mutableSetOf<String>()
        this.lowerColumnContextMap.forEach {
            if (it.value.containsKey(pos)) {
                // 本身key就是小写，所以不用转小写
                extraKeys.add(it.key)
            }
        }
        return extraKeys
    }
}