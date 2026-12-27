// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect


import com.alibaba.druid.DbType
import com.kit.dbsync.core.action.SqlChannelCallback
import com.kit.dbsync.core.dialect.common.*
import com.kit.dbsync.core.model.*
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.StatementType
import com.kit.dbsync.core.result.builder.RawSqlBuilder
import com.kit.dbsync.core.result.builder.SqlBuilder
import com.kit.dbsync.core.result.support.GenContext
import com.kit.dbsync.core.result.support.GenParams
import com.kit.dbsync.core.utils.Empty
import com.kit.dbsync.core.utils.Lookup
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
     * 当前方言的索引 SQL 生成所支持的索引属性。
     * 不同方言的索引元数据属性不同（如 Oracle 索引参数、PG WITH 参数、MySQL 前缀索引），
     * 跨方言对比时只比较两端方言都支持的属性；生成 SQL 时各目标方言只读取自己支持的属性。
     */
    val supportedIndexAttrs: List<Lookup<TableIndex, *>>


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
     * 为当前表的 SqlChannel 动态追加方言回调（如 SQL Server 的 INSERT 段落 IDENTITY_INSERT 开关）。
     * 默认不追加；各方言可覆盖并按 [sqlGenerator] 对应的表结构等情况返回回调列表。
     */
    fun sqlChannelCallbacks(sqlGenerator: SqlGenerator): List<SqlChannelCallback> = emptyList()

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

    /**
     * 查询存储过程（schema 级对象，不受 [TableNameSpace.tableNameList] 影响）
     * 默认不支持，返回空列表；各方言可覆盖实现
     */
    fun queryProcedures(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<DbProcedure> = emptyList()

    /**
     * 查询触发器；[TableNameSpace.tableNameList] 为空时查询当前 schema 下全部触发器
     * 默认不支持，返回空列表；各方言可覆盖实现
     */
    fun queryTriggers(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<TableTrigger> = emptyList()

    /**
     * 查询函数（schema 级对象，不受 [TableNameSpace.tableNameList] 影响）
     * 默认不支持，返回空列表；各方言可覆盖实现
     */
    fun queryFunctions(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<DbFunction> = emptyList()

    /**
     * 查询视图（schema 级对象，不受 [TableNameSpace.tableNameList] 影响）
     * 默认不支持，返回空列表；各方言可覆盖实现
     */
    fun queryViews(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<DbView> = emptyList()

    /**
     * 查询序列（schema 级对象，不受 [TableNameSpace.tableNameList] 影响）
     * 默认不支持，返回空列表；各方言可覆盖实现
     */
    fun querySequences(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<DbSequence> = emptyList()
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
            SqlType.DELETE -> {
                val (tableRow,keys) = params.getChangedItem(sqlType)
                DeleteSqlBuilder(
                    sqlGenerator,
                    keys,
                    Collections.singleton(tableRow)
                )
            }

            SqlType.InternalSqlTypes.DELETE_GROUP -> {
                val (tableRowList,keys) = params.getChangedItem(sqlType)
                if(tableRowList.isEmpty()){
                    return Empty
                }
                DeleteSqlBuilder(
                    sqlGenerator,
                    keys,
                    tableRowList
                )
            }

            SqlType.UPDATE_ALL ->{
                val (tableRow,keys) = params.getChangedItem(sqlType)
                UpdateSqlBuilder(
                    sqlGenerator,
                    Collections.singleton(tableRow),
                    isOnlyUpdateDiffColumn = false,
                    lowerLogicPrimaryKeys = keys
                )
            }

            SqlType.UPDATE_DIFF ->{
                val (tableRow,keys) = params.getChangedItem(sqlType)
                UpdateSqlBuilder(
                    sqlGenerator,
                    Collections.singleton(tableRow),
                    isOnlyUpdateDiffColumn = true,
                    lowerLogicPrimaryKeys = keys
                )
            }

            SqlType.InternalSqlTypes.UPDATE_ALL_GROUP ->{
                val (tableRowList,keys) = params.getChangedItem(sqlType)
                if(tableRowList.isEmpty()){
                    return Empty
                }
                UpdateSqlBuilder(
                    sqlGenerator,
                    tableRowList,
                    isOnlyUpdateDiffColumn = false,
                    lowerLogicPrimaryKeys = keys
                )
            }

            SqlType.InternalSqlTypes.UPDATE_DIFF_GROUP ->{
                val (tableRowList,keys) = params.getChangedItem(sqlType)
                if(tableRowList.isEmpty()){
                    return Empty
                }
                UpdateSqlBuilder(
                    sqlGenerator,
                    tableRowList,
                    isOnlyUpdateDiffColumn = true,
                    lowerLogicPrimaryKeys = keys
                )
            }


            SqlType.INSERT -> {
                val tableRow = params.getChangedItem(sqlType)
                InsertSqlBuilder(
                    sqlGenerator,
                    Collections.singleton(tableRow)
                )
            }

            SqlType.InternalSqlTypes.INSERT_GROUP -> {
                val tableRowList = params.getChangedItem(sqlType)
                InsertSqlBuilder(
                    sqlGenerator,
                    tableRowList
                )
            }

            SqlType.CUSTOM_DML,SqlType.CUSTOM_DDL -> {
                val sql = params.getChangedItem(sqlType)
                RawSqlBuilder(sql, sqlGenerator)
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
