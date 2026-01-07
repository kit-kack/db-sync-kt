package com.kit.dbsync.core.model

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.rule.impl.PrimaryKeysRule
import com.kit.dbsync.core.dialect.*
import com.zaxxer.hikari.util.DriverDataSource
import org.springframework.jdbc.core.RowMapperResultSetExtractor
import org.springframework.util.Assert
import java.sql.Connection
import java.sql.SQLException
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.isSubclassOf


/**
 * 解析表主键
 */
private val PRIMARY_KEY_ROW_EXTRACTOR = RowMapperResultSetExtractor(TablePrimaryKeyRowMapper())

class DatasourceHolder(
    val datasource: DriverDataSource,
    val schema: String?,
    val jdbcUrl: String,
    val dialect: String,
    val env: Env,
    val configFlyweight: ConfigFlyweight
){

    /**
     * 解析表字段
     */
    private val columnRowExtractor = RowMapperResultSetExtractor(TableColumnRowMapper(configFlyweight,dialect))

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
            return this.lowerTableCache[lowercaseTableName]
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
        table.lowerLogicPrimaryKeys.clear()
        // 从配置中获取主键
        val rule = this.configFlyweight.ruleResolver.getFirstMatchRule(table.tableName, PrimaryKeysRule::class)
        if(rule != null){
            if(rule.lowercaseKeys.isEmpty()){
                return
            }
            table.lowerLogicPrimaryKeys.addAll(rule.lowercaseKeys)
            return
        }
        // 无规则情况下默认取真实主键
        table.lowerLogicPrimaryKeys.addAll(table.primaryKeys.map { it.lowercase() })
    }

    /**
     * 解析表
     */
    private fun resolveTable(connection: Connection, schemaName: String?, tableName: String): Table? {
        try {
            connection.metaData.getTables(connection.catalog, schemaName, tableName, arrayOf("TABLE"))
                .use { tables ->
                    if (tables != null && tables.next()) {
                        val remarks = tables.getString("REMARKS")
                        return Table(
                            tables.getString("TABLE_NAME"),
                            remarks,
                            resolveTableColumnList(connection, schemaName, tableName),
                            resolvePrimaryKey(connection, schemaName, tableName),
                            resolveIndex(connection,schemaName,tableName)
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
    private fun resolvePrimaryKey(connection: Connection, schemaName: String?, tableName: String): MutableSet<String> {
        try {
            val pairList: List<Pair<String, String>> = connection.metaData.getPrimaryKeys(connection.catalog, schemaName, tableName).use { tables ->
                PRIMARY_KEY_ROW_EXTRACTOR.extractData(tables)
            }
            return pairList.map { it.first }.toMutableSet()
        } catch (e: SQLException) {
            throw RuntimeException(e)
        }
    }

    /**
     * 解析索引
     */
    @Throws(SQLException::class)
    private fun resolveIndex(connection: Connection, schemaName: String?, tableName: String): List<TableIndex> {
        try {
            val map = connection.metaData.getIndexInfo(connection.catalog, schemaName, tableName,false,false).use { tables ->
                RowMapperResultSetExtractor(LowercaseColumnMapRowMapper.INSTANCE).extractData(tables)
            }
            return map.groupBy { it["index_name"] as String }
                .map {
                    // TODO: 使用dialect生成index
                    val indexName = it.key
                    val columnOrElList = it.value.map { item ->
                        val columnName = item["column_name"] as String
                        val isDesc = item["asc_or_desc"]  == "D"
                        if(isDesc){
                            "$columnName desc"
                        }else{
                            columnName
                        }
                    }
                    val isUnique = it.value.first()["non_unique"] == "false"
                    val filterCondition = it.value.first()["filter_condition"]?.toString()
                    TableIndex(
                        indexName,
                        if(isUnique) "unique" else "",
                        columnOrElList,
                        filterCondition
                    )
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
    "postgresql" to PostgreSqlDialect(),
    "kingbase" to KingbaseDialect(),
    "oracle" to OracleDialect(),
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
