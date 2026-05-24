package com.kit.dbsync.core.query

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.DialectRegistry
import com.kit.dbsync.core.model.LowercaseColumnMapRowMapper
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TablePrimaryKeyRowMapper
import com.kit.dbsync.core.model.type.TypeMappingHelper
import com.kit.dbsync.core.query.QueryFlag.Companion.QUERY_INDEX
import org.springframework.jdbc.core.RowMapperResultSetExtractor
import java.sql.Connection
import java.sql.SQLException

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
    fun resolveAllTable(connection: Connection, schemaName: String?, queryFlag: QueryFlag): List<Table> {
        try {
            val tableMapList =
                connection.metaData.getTables(connection.catalog, schemaName, null, arrayOf("TABLE")).use {
                    LOWERCASE_RESULT_ROW_EXTRACTOR.extractData(it)
                }
            return tableMapList.stream().map {
                val tableName = it["table_name"] as String
                val tableComment = it["remarks"] as String?
                val tableNameSpace = TableNameSpace(tableName, schemaName, connection.catalog)
                Table(
                    schemaName,
                    tableName,
                    tableComment,
                    resolveTableColumnList(tableNameSpace),
                    resolvePrimaryKey(connection, tableNameSpace)
                ).apply {
                    decorateTable(connection, this, queryFlag)
                }
            }.toList()
        } catch (e: SQLException) {
            throw RuntimeException(e)
        }
    }


    /**
     * 解析表
     */
    fun resolveTable(connection: Connection, tableNameSpace: TableNameSpace, queryFlag: QueryFlag): Table? {
        try {
            connection.metaData.getTables(
                connection.catalog,
                tableNameSpace.schemaName,
                tableNameSpace.tableName,
                arrayOf("TABLE")
            )
                .use { tables ->
                    if (tables != null && tables.next()) {
                        val remarks = tables.getString("REMARKS")
                        val originTableName = tables.getString("TABLE_NAME")
                        return Table(
                            tableNameSpace.schemaName,
                            originTableName,
                            remarks,
                            resolveTableColumnList(tableNameSpace),
                            resolvePrimaryKey(connection, tableNameSpace)
                        ).also {
                            decorateTable(connection, it, queryFlag)
                        }
                    }
                    return null
                }
        } catch (e: SQLException) {
            throw RuntimeException(e)
        }
    }

    @Suppress("unused")
    private fun decorateTable(
        connection: Connection,
        table: Table,
        queryFlag: QueryFlag
    ) {
        // 是否需要查询表索引
        if (queryFlag has QUERY_INDEX) {
            table.indexList.addAll(currentDialectInstance.queryIndex(sqlQuery, table))
        }
    }


    /**
     * 解析表字段
     */
    @Throws(SQLException::class)
    fun resolveTableColumnList(tableNameSpace: TableNameSpace): List<TableColumn> {
        val columns = currentDialectInstance.queryColumns(sqlQuery, tableNameSpace)
        // 需要转换类型
        columns.forEach { column ->
            column.columnType.lowerHumanReadableType =
                TypeMappingHelper.convertType(column.columnType, currentDialect, targetDialect)
        }
        return columns
    }


    /**
     * 解析主键
     */
    @Throws(SQLException::class)
    fun resolvePrimaryKey(connection: Connection, tableNameSpace: TableNameSpace): List<String> {
        try {
            val pairList: List<Pair<String, Short>> =
                connection.metaData.getPrimaryKeys(
                    connection.catalog,
                    tableNameSpace.schemaName,
                    tableNameSpace.tableName
                ).use { tables ->
                    PRIMARY_KEY_ROW_EXTRACTOR.extractData(tables)
                }
            return pairList.asSequence().sortedBy { it.second }.map { it.first }.toList()
        } catch (e: SQLException) {
            throw RuntimeException(e)
        }
    }


}


data class TableNameSpace(val tableName: String, val schemaName: String?, val catalog: String?)

/**
 * 解析表主键
 */
internal val PRIMARY_KEY_ROW_EXTRACTOR = RowMapperResultSetExtractor(TablePrimaryKeyRowMapper())

/**
 * 小写字段解析
 */
internal val LOWERCASE_RESULT_ROW_EXTRACTOR = RowMapperResultSetExtractor(LowercaseColumnMapRowMapper.INSTANCE)


@JvmInline
value class QueryFlag private constructor(val value: Int) {
    companion object {
        val QUERY_DEFAULT = QueryFlag(0)
        val QUERY_INDEX = QueryFlag(0x001)
        val QUERY_ALL = QUERY_DEFAULT + QUERY_INDEX
    }

    /**
     * 是否包含某个标志
     */
    infix fun has(flag: QueryFlag): Boolean = value and flag.value != 0

    /**
     * 增加权限
     */
    operator fun plus(flag: QueryFlag): QueryFlag = QueryFlag(value or flag.value)
}
