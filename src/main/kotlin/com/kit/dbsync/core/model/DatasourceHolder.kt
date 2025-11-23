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
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.isSubclassOf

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

    private val lowerTableCache = ConcurrentHashMap<String, Table>()
    private val lowerLoadingTableCache = ConcurrentHashMap<String, Table>()
    fun resolveTable(tableName: String): Table?{
        val lowercaseTableName = tableName.lowercase()
        if (this.lowerTableCache.containsKey(lowercaseTableName)) {
            return this.lowerTableCache[tableName]
        }
        if(this.configFlyweight.configLoaded){
            val loadingTable = this.lowerLoadingTableCache.remove(lowercaseTableName)
            if(loadingTable != null){
                supplyLogicPrimaryKeys(loadingTable)
                this.lowerTableCache[lowercaseTableName] = loadingTable
                return loadingTable
            }
        }else{
            if (this.lowerLoadingTableCache.containsKey(lowercaseTableName)) {
                return this.lowerLoadingTableCache[lowercaseTableName]
            }
        }
        // 创建connection
        this.datasource.connection.use {
            // 解析表
            val table = resolveTable(it, this.schema,tableName) ?: return null
            if(this.configFlyweight.configLoaded){
                supplyLogicPrimaryKeys(table)
                // 缓存表结构
                this.lowerTableCache[lowercaseTableName] = table
            }else{
                this.lowerLoadingTableCache[lowercaseTableName] = table
            }
            return table
        }
    }

    /**
     * 准备好逻辑主键
     */
    private fun supplyLogicPrimaryKeys(table: Table){
        table.logicPrimaryKeys.clear()
        // 从配置中获取主键
        val rule = this.configFlyweight.ruleResolver.getFirstMatchRule(table.tableName, PrimaryKeysRule::class)
        if(rule != null){
            if(rule.all){
                // 添加所有字段
                table.columnList.forEach { col ->
                    table.logicPrimaryKeys.add(col.columnName)
                }
            }else{
                if(rule.lowercaseKeys.isNullOrEmpty()){
                    return;
                }
                // 这里使用库中字段的原始大小写格式
                val originKeys = rule.lowercaseKeys.map { lowerKey ->
                    table.columnList.find {
                        it.columnName.lowercase() == lowerKey
                    }!!.columnName
                }
                table.logicPrimaryKeys.addAll(originKeys)
            }
            return
        }
        // 无规则情况下默认取真实主键
        table.logicPrimaryKeys.addAll(table.primaryKeys)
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
                            tables.getString("TABLE_NAME"),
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
