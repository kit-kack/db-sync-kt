package com.kit.dbsync.core.model

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.rule.impl.PrimaryKeysRule
import com.kit.dbsync.core.dialect.*
import com.zaxxer.hikari.util.DriverDataSource
import org.springframework.util.Assert
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.isSubclassOf


class DatasourceHolder(
    val datasource: DriverDataSource,
    val schema: String?,
    val jdbcUrl: String,
    val dialect: String,
    val env: Env,
    val configFlyweight: ConfigFlyweight
) : DatasourceHelper(configFlyweight.typeMappingHelper, dialect) {

    /**
     * Dialect实例
     */
    internal val dialectInstance: Dialect by lazy {
        loadDialect(this.dialect)
    }

    private val lowerTableCache = ConcurrentHashMap<String, Table>()
    private val lowerLoadingTableCache = ConcurrentHashMap<String, Table>()
    fun resolveTable(tableName: String): Table? {
        val lowercaseTableName = tableName.lowercase()
        if (this.lowerTableCache.containsKey(lowercaseTableName)) {
            return this.lowerTableCache[lowercaseTableName]
        }
        if (this.configFlyweight.configLoaded) {
            val loadingTable = this.lowerLoadingTableCache.remove(lowercaseTableName)
            if (loadingTable != null) {
                supplyLogicPrimaryKeys(loadingTable)
                this.lowerTableCache[lowercaseTableName] = loadingTable
                return loadingTable
            }
        } else {
            if (this.lowerLoadingTableCache.containsKey(lowercaseTableName)) {
                return this.lowerLoadingTableCache[lowercaseTableName]
            }
        }
        // 创建connection
        this.datasource.connection.use {
            val finalTableName = if (it.metaData.storesUpperCaseIdentifiers()) {
                tableName.uppercase()
            } else if (it.metaData.storesLowerCaseIdentifiers()) {
                lowercaseTableName
            } else {
                tableName
            }
            // 解析表
            val table = resolveTable(it, this.schema, finalTableName) ?: return null
            if (this.configFlyweight.configLoaded) {
                supplyLogicPrimaryKeys(table)
                // 缓存表结构
                this.lowerTableCache[lowercaseTableName] = table
            } else {
                this.lowerLoadingTableCache[lowercaseTableName] = table
            }
            // 解析索引
            val indexList =
                this.dialectInstance.queryIndex(this.configFlyweight.sqlTemplate, table, this.schema, this.env)
            table.indexList.addAll(indexList)

            return table
        }
    }

    /**
     * 准备好逻辑主键
     */
    private fun supplyLogicPrimaryKeys(table: Table) {
        table.lowerLogicPrimaryKeys.clear()
        // 从配置中获取主键
        val rule = this.configFlyweight.ruleResolver.getFirstMatchRule(table.tableName, PrimaryKeysRule::class)
        if (rule != null) {
            if (rule.lowercaseKeys.isEmpty()) {
                return
            }
            table.lowerLogicPrimaryKeys.addAll(rule.lowercaseKeys)
            return
        }
        // 无规则情况下默认取真实主键
        table.lowerLogicPrimaryKeys.addAll(table.primaryKeys.map { it.lowercase() })
    }


    /**
     * SQL关键字Set
     */
    internal val sqlKeywordSet: Set<String> by lazy {
        resolveSqlKeywords()
    }

    /**
     * 获取SQL关键字
     */
    private fun resolveSqlKeywords(): Set<String> {
        return this.datasource.connection.use {
            val sqlKeywords = it.metaData.sqlKeywords.split(",")

            sqlKeywords.mapTo(mutableSetOf()) { keyword ->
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