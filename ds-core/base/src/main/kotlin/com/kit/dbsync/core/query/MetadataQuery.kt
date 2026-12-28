package com.kit.dbsync.core.query

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.DialectRegistry
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.DbFunction
import com.kit.dbsync.core.model.DbSequence
import com.kit.dbsync.core.model.DbView
import com.kit.dbsync.core.model.LiteTable
import com.kit.dbsync.core.model.DbProcedure
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.TableTrigger
import com.kit.dbsync.core.model.type.TypeMappingResolver
import com.kit.dbsync.core.utils.MAX_IN_CLAUSE_EXPRESSION_COUNT
import java.sql.Connection
import java.sql.SQLException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor

class MetadataQuery(
    private val sqlQuery: SqlQuery,
    private val currentDialect: String,
    private val targetDialect: String,
    private val executor: Executor,
    private val typeMappingResolver: TypeMappingResolver = TypeMappingResolver.BUILTIN,
) {
    /**
     * Dialect实例
     */
    val currentDialectInstance: Dialect = DialectRegistry.load(currentDialect)


    /**
     * 解析所有表
     */
    fun resolveAllLiteTable(connection: Connection, schemaName: String?): List<LiteTable> {
        val tableNameSpace = TableNameSpace(emptyList(), schemaName ?: connection.schema, connection.catalog)
        return currentDialectInstance.queryTables(sqlQuery, tableNameSpace)
    }


    /**
     * 解析表
     */
    fun resolveTableList(tableNameSpace: TableNameSpace): List<Table> {
        // 表名 IN 参数分批，避免超过 Oracle 的 IN 列表 1000 个表达式上限
        if (tableNameSpace.tableNameList.size > MAX_IN_CLAUSE_EXPRESSION_COUNT) {
            return tableNameSpace.tableNameList
                .chunked(MAX_IN_CLAUSE_EXPRESSION_COUNT)
                .flatMap { batch ->
                    resolveTableList(tableNameSpace.copy(tableNameList = batch))
                }
        }
        try {
            val tableListFuture =
                CompletableFuture.supplyAsync({ currentDialectInstance.queryTables(sqlQuery, tableNameSpace) },executor)
            val tableColumnFuture =
                CompletableFuture.supplyAsync({ currentDialectInstance.queryColumns(sqlQuery, tableNameSpace) },executor)
            val tableIndexFuture =
                CompletableFuture.supplyAsync({ currentDialectInstance.queryIndex(sqlQuery, tableNameSpace) },executor)
            val tableForeignKeyFuture =
                CompletableFuture.supplyAsync({ currentDialectInstance.queryForeignKeys(sqlQuery, tableNameSpace) },executor)

            CompletableFuture.allOf(tableListFuture, tableColumnFuture, tableIndexFuture, tableForeignKeyFuture).join()
            val tableMap = tableListFuture.get().associateBy { it.tableName }

            val tableIndexMap = tableIndexFuture.get().groupBy { it.tableName }
            val tableForeignKeyMap = tableForeignKeyFuture.get().groupBy { it.tableName }

            val tableColumnList = tableColumnFuture.get()
            // 需要转换类型
            tableColumnList.forEach { column ->
                column.columnType.lowerHumanReadableType =
                    typeMappingResolver.convertType(column.columnType, currentDialect, targetDialect)
            }
            val tableColumnMap = tableColumnList.groupBy { it.tableName }

            return tableMap.map { (tableName, liteTable) ->
                val indexList = tableIndexMap[tableName] ?: emptyList()
                val foreignKeyList = tableForeignKeyMap[tableName] ?: emptyList()
                // 解析注解
                Table(
                    tableNameSpace.schemaName,
                    liteTable.tableName,
                    liteTable.tableComment,
                    tableColumnMap[tableName] ?: emptyList(),
                    resolvePrimaryKeyFromIndex(indexList),
                    indexList,
                    foreignKeyList
                )
            }

        } catch (e: SQLException) {
            throw RuntimeException(e)
        }
    }

    /**
     * 解析当前 schema 下的存储过程（schema 级对象，不受 tableNameList 影响）
     */
    fun resolveProcedures(tableNameSpace: TableNameSpace): List<DbProcedure> {
        return currentDialectInstance.queryProcedures(sqlQuery, tableNameSpace)
    }

    /**
     * 解析触发器，tableNameList 为空时解析当前 schema 下全部触发器
     */
    fun resolveTriggers(tableNameSpace: TableNameSpace): List<TableTrigger> {
        // 表名 IN 参数分批，避免超过 Oracle 的 IN 列表 1000 个表达式上限
        if (tableNameSpace.tableNameList.size > MAX_IN_CLAUSE_EXPRESSION_COUNT) {
            return tableNameSpace.tableNameList
                .chunked(MAX_IN_CLAUSE_EXPRESSION_COUNT)
                .flatMap { batch ->
                    resolveTriggers(tableNameSpace.copy(tableNameList = batch))
                }
        }
        return currentDialectInstance.queryTriggers(sqlQuery, tableNameSpace)
    }

    /**
     * 解析当前 schema 下的函数
     */
    fun resolveFunctions(tableNameSpace: TableNameSpace): List<DbFunction> {
        return currentDialectInstance.queryFunctions(sqlQuery, tableNameSpace)
    }

    /**
     * 解析当前 schema 下的视图
     */
    fun resolveViews(tableNameSpace: TableNameSpace): List<DbView> {
        return currentDialectInstance.queryViews(sqlQuery, tableNameSpace)
    }

    /**
     * 解析当前 schema 下的序列
     */
    fun resolveSequences(tableNameSpace: TableNameSpace): List<DbSequence> {
        return currentDialectInstance.querySequences(sqlQuery, tableNameSpace)
    }

    private fun resolvePrimaryKeyFromIndex(indexList: List<TableIndex>): List<String> {
        val primaryIndex = indexList.firstOrNull { it.isType(IndexType.PRIMARY) } ?: return emptyList()
        return primaryIndex.columnOrElList.map { it.buildStrWithoutQuote() }
    }

}


data class TableNameSpace(val tableNameList: List<String>, val schemaName: String?, val catalog: String?) {

    fun toMap(): Map<String, Any?> {
        return mapOf(
            TABLE_LIST_PARAM to tableNameList,
            SCHEMA_PARAM to schemaName
        )
    }
}
