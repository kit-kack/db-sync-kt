// Created by kitkack on 2025/7/4.
package com.kit.dbsync.model

import com.kit.dbsync.config.Env
import com.kit.dbsync.config.LookupKey
import com.kit.dbsync.config.Magics
import com.kit.dbsync.config.SqlTemplate
import com.kit.dbsync.log.log
import org.springframework.jdbc.core.RowMapperResultSetExtractor
import java.sql.Connection
import java.sql.SQLException
import java.util.concurrent.ConcurrentHashMap

// 缓存表结构，避免重复解析
private val DEV_TABLE_MODEL_MAP = LookupKey("开发环境表结构缓存"){
    ConcurrentHashMap<String, Table>()
}
private val TEST_TABLE_MODEL_MAP = LookupKey("测试环境表结构缓存"){
    ConcurrentHashMap<String, Table>()
}


/**
 * 解析表，优先走缓存
 */
fun SqlTemplate.viewTable(env: Env, tableName: String): Table?{
    val tableMap = if (env === Env.DEV) this.configFlyweight[DEV_TABLE_MODEL_MAP] else this.configFlyweight[TEST_TABLE_MODEL_MAP]
    if (tableMap.containsKey(tableName)) {
        return tableMap[tableName]
    }
    // 获取数据源
    val holder = if(env === Env.DEV) this.configFlyweight.devDatasourceHolder else this.configFlyweight.testDatasourceHolder

    // 创建connection
    holder.datasource.connection.use {
        // 解析表
        val table = resolveTable(it, holder.schema,tableName) ?: return null

        // 补充主键
        if(table.primaryKeys.isEmpty()){
            // 从配置中获取主键
            val property = this.configFlyweight.dataTableList[tableName] ?: return null
            if(property is String){
                table.primaryKeys.addAll(property.split(","))
            } else if(property == Magics.ALL){
                table.columnList.forEach { col ->
                    table.primaryKeys.add(col.columnName)
                }
            }
        }
        // 缓存表结构
        tableMap[tableName] = table
        log("解析表结构 [[$tableName]] 成功",env, resolveSchema = true)
        return table
    }
}


/**
 * 解析表
 */
private fun resolveTable(connection: Connection, schemaName: String?, tableName: String?): Table? {
    try {
        connection.metaData.getTables(connection.catalog, schemaName, tableName, arrayOf("TABLE"))
            .use { tables ->
                if (tables != null && tables.next()) {
                    val remarks = tables.getString("REMARKS")
                    return Table(
                        tableName!!,
                        remarks,
                        resolveTableColumnList(connection, schemaName, tableName),
                        resolvePrimaryKey(connection, schemaName, tableName)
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
private val COLUMN_ROW_EXTRACTOR = RowMapperResultSetExtractor(TableColumnRowMapper())

@Throws(SQLException::class)
private fun resolveTableColumnList(
    connection: Connection,
    schemaName: String?,
    tableName: String?
): MutableList<TableColumn> {
    try {
        connection.metaData.getColumns(connection.catalog, schemaName, tableName, null).use { tables ->
            return COLUMN_ROW_EXTRACTOR.extractData(tables)
        }
    } catch (e: SQLException) {
        throw RuntimeException(e)
    }
}


/**
 * 解析表主键
 */
private val PRIMARY_KEY_ROW_EXTRACTOR = RowMapperResultSetExtractor(TablePrimaryKeyRowMapper())
@Throws(SQLException::class)
private fun resolvePrimaryKey(connection: Connection, schemaName: String?, tableName: String?): MutableSet<String> {
    try {
        connection.metaData.getPrimaryKeys(connection.catalog, schemaName, tableName).use { tables ->
            return PRIMARY_KEY_ROW_EXTRACTOR.extractData(tables).toMutableSet()
        }
    } catch (e: SQLException) {
        throw RuntimeException(e)
    }
}