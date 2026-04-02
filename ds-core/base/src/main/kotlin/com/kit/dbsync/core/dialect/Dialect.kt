// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect


import com.kit.dbsync.core.dialect.common.*
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.type.TypeMappingHelper
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.StatementType
import com.kit.dbsync.core.result.builder.SqlBuilder
import com.kit.dbsync.core.result.support.GenContext
import com.kit.dbsync.core.result.support.GenParams
import com.kit.dbsync.core.utils.Empty
import com.kit.dbsync.core.utils.None
import com.kit.dbsync.core.utils.Option
import com.kit.dbsync.core.utils.Some

interface Dialect {
    /**
     * SQL关键字转义符号
     */
    val keywordQuote: Pair<Char, Char>

    /**
     * 优化表字段属性
     * @param column 字段属性
     * @param lowerResultMap JDBC metadata getColumns查询转小写单行结果
     */
    fun optimizeTableColumn(column: TableColumn, lowerResultMap: Map<String, Any?>): TableColumn = column

    /**
     * 保存到本地文件内容时处理转义字符
     */
    fun translateEscapeCharsWhenStorage(
        value: Any,
        columnType: TableColumnType,
        context: GenContext
    ): String


    /**
     * 生成sql语句
     * @param sqlType sql类型
     * @param params 参数
     */
    fun genSql(
        sqlType: SqlType<*>,
        sqlGenerator: SqlGenerator,
        params: GenParams
    ): Option<SqlBuilder> {
        return defaultGenSql(sqlType, sqlGenerator, params)
    }

    /**
     * 查询表字段
     */
    fun queryColumns(sqlRunner: SqlRunner, table: Table, typeMappingHelper: TypeMappingHelper): List<TableColumn>

    /**
     * 查询索引
     */
    fun queryIndex(sqlRunner: SqlRunner, table: Table): List<TableIndex>
}


/**
 * 如果可以生成dml语句，返回生成的sql语句，否则返回null
 */
@Suppress("unchecked_cast")
internal fun defaultGenSql(
    sqlType: SqlType<*>,
    sqlGenerator: SqlGenerator,
    params: GenParams
): Option<SqlBuilder> {
    if (sqlType === SqlType.TRUNCATE) {
        return Some(TruncateSqlBuilder(sqlGenerator))
    }
    if (sqlType.statementType == StatementType.DML) {
        val tableRowList = params.getChangedItem(SqlType.BATCH_INSERT)
        if (tableRowList.isEmpty()) {
            return Empty
        }
        val table = sqlGenerator.table

        val sqlBuilder = when (sqlType) {
            SqlType.BATCH_INSERT, SqlType.BATCH_INSERT_WITHOUT_DELETE -> InsertSqlBuilder(
                sqlGenerator,
                tableRowList
            ).also {
                if (sqlType == SqlType.BATCH_INSERT) {
                    it.prefixBuilder = DeleteSqlBuilder(sqlGenerator, table.lowerLogicPrimaryKeys, tableRowList)
                }
            }

            SqlType.BATCH_DELETE -> DeleteSqlBuilder(
                sqlGenerator,
                table.lowerLogicPrimaryKeys,
                tableRowList
            )

            SqlType.BATCH_DELETE_GROUP -> DeleteSqlBuilder(
                sqlGenerator,
                tableRowList.first().keys,
                tableRowList
            )

            SqlType.BATCH_UPDATE_ALL -> UpdateSqlBuilder(
                sqlGenerator,
                false,
                tableRowList
            )

            SqlType.BATCH_UPDATE_DIFF -> UpdateSqlBuilder(
                sqlGenerator,
                true,
                tableRowList
            )

            else -> return None
        }
        return Some(sqlBuilder)
    }

    if (sqlType == SqlType.DROP_COLUMN) {
        return Some(ColumnDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType)))
    }
    return None
}

typealias SqlRunner = (sql: String) -> List<Map<String, Any?>>