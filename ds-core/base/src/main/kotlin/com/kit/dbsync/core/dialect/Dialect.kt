// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect


import com.alibaba.druid.DbType
import com.kit.dbsync.core.dialect.common.ColumnDropSqlBuilder
import com.kit.dbsync.core.dialect.common.DeleteSqlBuilder
import com.kit.dbsync.core.dialect.common.InsertSqlBuilder
import com.kit.dbsync.core.dialect.common.TruncateSqlBuilder
import com.kit.dbsync.core.model.*
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.StatementType
import com.kit.dbsync.core.result.builder.SqlBuilder
import com.kit.dbsync.core.result.support.GenContext
import com.kit.dbsync.core.result.support.GenParams
import com.kit.dbsync.core.utils.None
import com.kit.dbsync.core.utils.Option
import com.kit.dbsync.core.utils.Some
import java.util.*

interface Dialect {
    /**
     * SQL关键字转义符号
     */
    val keywordQuote: Pair<Char, Char>

    /**
     * Druid数据库类型
     */
    val dbType: DbType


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
     * 查询表及其注释
     */
    fun queryTables(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<LiteTable>

    /**
     * 查询表字段
     */
    fun queryColumns(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<TableColumn>

    /**
     * 查询索引
     */
    fun queryIndex(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<TableIndex>

    /**
     * 查询外键
     */
    fun queryForeignKeys(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<TableForeignKey>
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
        val sqlBuilder = when (sqlType) {
            SqlType.INSERT_WITH_DELETE -> {
                val (tableRow,keys) = params.getChangedItem(sqlType)
                InsertSqlBuilder(
                    sqlGenerator,
                    Collections.singleton(tableRow)
                ).apply {
                    prefixBuilder = DeleteSqlBuilder(sqlGenerator, keys, tableRowList)
                }
            }
            SqlType.INSERT -> {
                val tableRow = params.getChangedItem(sqlType)
                InsertSqlBuilder(
                    sqlGenerator,
                    Collections.singleton(tableRow)
                )
            }
//
//            SqlType.BATCH_INSERT_WITHOUT_DELETE -> {
//                val tableRowList = params.getChangedItem(sqlType)
//                InsertSqlBuilder(
//                    sqlGenerator,
//                    tableRowList
//                )
//            }
//
//            SqlType.BATCH_DELETE -> {
//                val (tableRowList,keys) = params.getChangedItem(sqlType)
//                if (tableRowList.isEmpty()) {
//                    return Empty
//                }
//                DeleteSqlBuilder(
//                    sqlGenerator,
//                    keys,
//                    tableRowList
//                )
//            }
//
//            SqlType.BATCH_DELETE_GROUP -> {
//                val (tableRowList,keys) = params.getChangedItem(sqlType)
//                if (tableRowList.isEmpty()) {
//                    return Empty
//                }
//                DeleteSqlBuilder(
//                    sqlGenerator,
//                    keys,
//                    tableRowList
//                )
//            }
//
//            SqlType.BATCH_UPDATE_ALL ->{
//                val (tableRowList,keys) = params.getChangedItem(sqlType)
//                if (tableRowList.isEmpty()) {
//                    return Empty
//                }
//                UpdateSqlBuilder(
//                    sqlGenerator,
//                    tableRowList,
//                    isOnlyUpdateDiffColumn = false,
//                    lowerLogicPrimaryKeys = keys
//                )
//            }
//
//            SqlType.BATCH_UPDATE_DIFF ->{
//                val (tableRowList,keys) = params.getChangedItem(sqlType)
//                if (tableRowList.isEmpty()) {
//                    return Empty
//                }
//                UpdateSqlBuilder(
//                    sqlGenerator,
//                    tableRowList,
//                    isOnlyUpdateDiffColumn = true,
//                    lowerLogicPrimaryKeys = keys
//                )
//            }

            else -> return None
        }
        return Some(sqlBuilder)
    }

    if (sqlType == SqlType.DROP_COLUMN) {
        return Some(ColumnDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType)))
    }
    return None
}
