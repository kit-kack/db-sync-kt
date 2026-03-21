// Created by kitkack on 2026/2/7.
package com.kit.dbsync.core.model

import com.kit.dbsync.core.dialect.*
import com.kit.dbsync.core.model.type.TypeMappingHelper
import org.springframework.jdbc.core.RowMapperResultSetExtractor
import org.springframework.util.Assert
import java.sql.Connection
import java.sql.SQLException
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.isSubclassOf

/**
 * 解析表主键
 */
private val PRIMARY_KEY_ROW_EXTRACTOR = RowMapperResultSetExtractor(TablePrimaryKeyRowMapper())

/**
 * 小写字段解析
 */
private val LOWERCASE_RESULT_ROW_EXTRACTOR = RowMapperResultSetExtractor(LowercaseColumnMapRowMapper.INSTANCE)


open class DatasourceHelper(typeMappingHelper: TypeMappingHelper, currentDialect: String) {
    /**
     * Dialect实例
     */
    internal val dialectInstance: Dialect = loadDialect(currentDialect)

    /**
     * 解析表字段
     */
    private val columnRowExtractor =
        RowMapperResultSetExtractor(TableColumnRowMapper(typeMappingHelper, currentDialect, dialectInstance))


    /**
     * 解析所有表
     */
    fun resolveAllTable(connection: Connection, schemaName: String?): List<Table> {
        try {
            val tableMapList =
                connection.metaData.getTables(connection.catalog, schemaName, null, arrayOf("TABLE")).use {
                    LOWERCASE_RESULT_ROW_EXTRACTOR.extractData(it)
                }
            return tableMapList.stream().map {
                val tableName = it["table_name"] as String
                val tableComment = it["remarks"] as String?
                Table(
                    tableName,
                    tableComment,
                    resolveTableColumnList(connection, schemaName, tableName),
                    resolvePrimaryKey(connection, schemaName, tableName)
                )
            }.toList()
        } catch (e: SQLException) {
            throw RuntimeException(e)
        }
    }

    /**
     * 解析表
     */
    fun resolveTable(connection: Connection, schemaName: String?, tableName: String): Table? {
        try {
            connection.metaData.getTables(connection.catalog, schemaName, tableName, arrayOf("TABLE"))
                .use { tables ->
                    if (tables != null && tables.next()) {
                        val remarks = tables.getString("REMARKS")
                        val originTableName = tables.getString("TABLE_NAME")
                        return Table(
                            originTableName,
                            remarks,
                            resolveTableColumnList(connection, schemaName, originTableName),
                            resolvePrimaryKey(connection, schemaName, originTableName)
                        )
                    }
                    return null
                }
        } catch (e: SQLException) {
            throw RuntimeException(e)
        }
    }


    /**
     * 解析表字段
     */
    @Throws(SQLException::class)
    fun resolveTableColumnList(
        connection: Connection,
        schemaName: String?,
        tableName: String?
    ): MutableList<TableColumn> {
        try {
            connection.metaData.getColumns(connection.catalog, schemaName, tableName, null).use { tables ->
                return columnRowExtractor.extractData(tables)
            }
        } catch (e: SQLException) {
            throw RuntimeException(e)
        }
    }


    /**
     * 解析主键
     */
    @Throws(SQLException::class)
    fun resolvePrimaryKey(connection: Connection, schemaName: String?, tableName: String): List<String> {
        try {
            val pairList: List<Pair<String, Short>> =
                connection.metaData.getPrimaryKeys(connection.catalog, schemaName, tableName).use { tables ->
                    PRIMARY_KEY_ROW_EXTRACTOR.extractData(tables)
                }
            return pairList.asSequence().sortedBy { it.second }.map { it.first }.toList()
        } catch (e: SQLException) {
            throw RuntimeException(e)
        }
    }
}

internal val DEFAULT_DIALECT_LOOKUP_MAP = mapOf(
    "mysql" to MySqlDialect(),
    "postgresql" to PostgreSqlDialect(),
    "kingbase" to KingbaseDialect(),
    "oracle" to OracleDialect(),
)

/**
 * 加载Dialect实例
 */
private fun loadDialect(path: String): Dialect {
    DEFAULT_DIALECT_LOOKUP_MAP[path.lowercase()]?.let { return it }
    try {
        val clazz = Class.forName(path).kotlin
        Assert.isTrue(clazz.isSubclassOf(Dialect::class), "$path 必须为Dialect的实现类")
        return clazz.createInstance() as Dialect
    } catch (e: Exception) {
        throw RuntimeException("加载Dialect失败", e)
    }
}