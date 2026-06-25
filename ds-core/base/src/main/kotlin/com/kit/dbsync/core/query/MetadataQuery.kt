package com.kit.dbsync.core.query

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.DialectRegistry
import com.kit.dbsync.core.model.*
import com.kit.dbsync.core.model.type.TypeMappingHelper
import org.springframework.jdbc.core.RowMapperResultSetExtractor
import java.sql.Connection
import java.sql.SQLException
import java.util.concurrent.CompletableFuture

class MetadataQuery(
    private val sqlQuery: SqlQuery,
    private val currentDialect: String,
    private val targetDialect: String
) {
    /**
     * Dialect实例
     */
    val currentDialectInstance: Dialect = DialectRegistry.load(currentDialect)


    /**
     * 解析所有表
     */
    fun resolveAllLiteTable(connection: Connection, schemaName: String?): List<LiteTable> {
        try {
            val tableMapList =
                connection.metaData.getTables(connection.catalog, schemaName, null, arrayOf("TABLE")).use {
                    LOWERCASE_RESULT_ROW_EXTRACTOR.extractData(it)
                }
            return tableMapList.stream().map {
                val tableName = it["table_name"] as String
                val tableComment = it["remarks"] as String?
                LiteTable(
                    tableName,
                    tableComment
                )
            }.toList()
        } catch (e: SQLException) {
            throw RuntimeException(e)
        }
    }


    /**
     * 解析表
     */
    fun resolveTableList(tableNameSpace: TableNameSpace): List<Table> {
        try {
            val tableListFuture =
                CompletableFuture.supplyAsync { currentDialectInstance.queryTables(sqlQuery, tableNameSpace) }
            val tableColumnFuture =
                CompletableFuture.supplyAsync { currentDialectInstance.queryColumns(sqlQuery, tableNameSpace) }
            val tableIndexFuture =
                CompletableFuture.supplyAsync { currentDialectInstance.queryIndex(sqlQuery, tableNameSpace) }

            CompletableFuture.allOf(tableListFuture, tableColumnFuture, tableIndexFuture).join()
            val tableMap = tableListFuture.get().associateBy { it.tableName }

            val tableIndexMap = tableIndexFuture.get().groupBy { it.tableName }

            val tableColumnList = tableColumnFuture.get()
            // 需要转换类型
            tableColumnList.forEach { column ->
                column.columnType.lowerHumanReadableType =
                    TypeMappingHelper.convertType(column.columnType, currentDialect, targetDialect)
            }
            val tableColumnMap = tableColumnList.groupBy { it.tableName }

            return tableMap.map { (tableName, liteTable) ->
                val indexList = tableIndexMap[tableName] ?: emptyList()
                // 解析注解
                Table(
                    tableNameSpace.schemaName,
                    liteTable.tableName,
                    liteTable.tableComment,
                    tableColumnMap[tableName] ?: emptyList(),
                    resolvePrimaryKeyFromIndex(indexList),
                    indexList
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


/**
 * 小写字段解析
 */
internal val LOWERCASE_RESULT_ROW_EXTRACTOR = RowMapperResultSetExtractor(LowercaseColumnMapRowMapper.INSTANCE)
