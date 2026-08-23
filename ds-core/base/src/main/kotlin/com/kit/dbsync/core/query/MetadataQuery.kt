package com.kit.dbsync.core.query

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.DialectRegistry
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.LiteTable
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.type.TypeMappingHelper
import java.sql.Connection
import java.sql.SQLException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor

class MetadataQuery(
    private val sqlQuery: SqlQuery,
    private val currentDialect: String,
    private val targetDialect: String,
    private val executor: Executor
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
                    TypeMappingHelper.convertType(column.columnType, currentDialect, targetDialect)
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

