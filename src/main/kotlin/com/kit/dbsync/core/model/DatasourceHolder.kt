package com.kit.dbsync.core.model

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.rule.impl.PrimaryKeysRule
import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.MySqlDialect
import com.kit.dbsync.core.dialect.PostgreSqlDialect
import com.zaxxer.hikari.util.DriverDataSource
import org.springframework.jdbc.core.RowMapperResultSetExtractor
import org.springframework.util.Assert
import java.sql.Connection
import java.sql.SQLException
import java.util.concurrent.ConcurrentHashMap
import kotlin.collections.set
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.isSubclassOf
import kotlin.use

/**
 * 解析表字段
 */
private val COLUMN_ROW_EXTRACTOR = RowMapperResultSetExtractor(TableColumnRowMapper())
/**
 * 解析表主键
 */
private val PRIMARY_KEY_ROW_EXTRACTOR = RowMapperResultSetExtractor(TablePrimaryKeyRowMapper())

class DatasourceHolder(
    val datasource: DriverDataSource,
    val schema: String?,
    val jdbcUrl: String,
    private val dialect: String,
    val env: Env,
    val configFlyweight: ConfigFlyweight
){



    /**
     * Dialect实例
     */
    internal val dialectInstance: Dialect by lazy {
        loadDialect(this.dialect)
    }

    private val tableCache = ConcurrentHashMap<String, Table>()
    private val loadingTableCache = ConcurrentHashMap<String, Table>()
    fun resolveTable(tableName: String): Table?{
        if (this.tableCache.containsKey(tableName)) {
            return this.tableCache[tableName]
        }
        if(this.configFlyweight.configLoaded){
            val loadingTable = this.loadingTableCache.remove(tableName)
            if(loadingTable != null){
                supplyPrimaryKeysIfNecessary(loadingTable)
                this.tableCache[tableName] = loadingTable
                return loadingTable
            }
        }else{
            if (this.loadingTableCache.containsKey(tableName)) {
                return this.loadingTableCache[tableName]
            }
        }
        // 创建connection
        this.datasource.connection.use {
            // 解析表
            val table = resolveTable(it, this.schema,tableName) ?: return null
            if(this.configFlyweight.configLoaded){
                supplyPrimaryKeysIfNecessary(table)
                // 缓存表结构
                this.tableCache[tableName] = table
            }else{
                this.loadingTableCache[tableName] = table
            }
            return table
        }
    }

    /**
     * 如果表不存在主键，则从配置中获取
     */
    private fun supplyPrimaryKeysIfNecessary(table: Table){
        if(table.primaryKeys.isEmpty()){
            // 从配置中获取主键
            val rule = this.configFlyweight.ruleResolver.getFirstMatchRule(table.tableName, PrimaryKeysRule::class)
            if(rule != null){
                if(rule.all){
                    // 添加所有字段
                    table.columnList.forEach { col ->
                        table.primaryKeys.add(col.columnName)
                    }
                }else if(!rule.keys.isNullOrEmpty()){
                    table.primaryKeys.addAll(rule.keys)
                }
            }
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
     * 解析主键
     */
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


    /**
     * SQL关键字Set
     */
    internal val sqlKeywordSet:Set<String>  by lazy {
        resolveSqlKeywords()
    }
    /**
     * 获取SQL关键字
     */
    private fun resolveSqlKeywords(): Set<String> {
        return this.datasource.connection.use {
            val sqlKeywords = it.metaData.sqlKeywords.split(",")

            sqlKeywords.mapTo(mutableSetOf()){ keyword ->
                keyword.lowercase()
            }.apply {
                add("describe")
            }
        }
    }
}


internal val DEFAULT_DIALECT_LOOKUP_MAP = mapOf(
    "mysql" to MySqlDialect(),
    "postgresql" to PostgreSqlDialect()
)
/**
 * 加载Dialect实例
 */
private fun loadDialect(path: String): Dialect{
    DEFAULT_DIALECT_LOOKUP_MAP[path.lowercase()]?.let { return it }
    try{
        val clazz = Class.forName(path).kotlin
        Assert.isTrue(clazz.isSubclassOf(Dialect::class),"$path 必须为Dialect的实现类")
        return clazz.createInstance() as Dialect
    }catch (e: Exception){
        throw RuntimeException("加载Dialect失败",e)
    }
}
