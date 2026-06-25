package com.kit.dbsync.core.config

import com.kit.dbsync.core.config.rule.impl.PrimaryKeysRule
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.query.MetadataQuery
import com.kit.dbsync.core.query.QueryFlag
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.result.KeywordHandleFunc
import com.kit.dbsync.core.result.SqlOutputStyle
import com.kit.kitool.console.table.Tableful
import com.zaxxer.hikari.util.DriverDataSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.util.concurrent.ConcurrentHashMap

class DatasourceHolder(
    val datasource: DriverDataSource,
    val schema: String?,
    currentDialect: String,
    targetDialect: String,
    val env: Env,
    val configFlyweight: ConfigFlyweight
) {
    val namedParameterJdbcTemplate = NamedParameterJdbcTemplate(datasource)
    val sqlQuery = SqlQuery(namedParameterJdbcTemplate)
    val metadataQuery = MetadataQuery(sqlQuery, currentDialect, targetDialect)

    init {
        this.sqlQuery.useConnection { conn ->
            val dbName = conn.metaData.databaseProductName
            val dbVersion = conn.metaData.databaseProductVersion
            val dbMajorVersion = conn.metaData.databaseMajorVersion
            sqlQuery.dbMajorVersion = dbMajorVersion
            val dbMinorVersion = conn.metaData.databaseMinorVersion
            val output = Tableful.of()
                .buildTable(
                    Tableful.Row.of("Database Name", dbName),
                    Tableful.Row.of("Version", dbVersion),
                    Tableful.Row.of("Major Version", dbMajorVersion),
                    Tableful.Row.of("Minor Version", dbMinorVersion)
                ).endWithStr()
            configFlyweight.triggerEvent(LogEvent("${env.name}数据库信息:\n$output"))
        }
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
        return sqlQuery.useConnection {
            val finalTableName = if (it.metaData.storesUpperCaseIdentifiers()) {
                tableName.uppercase()
            } else if (it.metaData.storesLowerCaseIdentifiers()) {
                lowercaseTableName
            } else {
                tableName
            }
            // 解析表
            val tableNameSpace = TableNameSpace(finalTableName, this.schema, it.catalog)
            val table = metadataQuery.resolveTable(it, tableNameSpace, QueryFlag.QUERY_ALL) ?: return@useConnection null
            if (this.configFlyweight.configLoaded) {
                supplyLogicPrimaryKeys(table)
                // 缓存表结构
                this.lowerTableCache[lowercaseTableName] = table
            } else {
                this.lowerLoadingTableCache[lowercaseTableName] = table
            }
            table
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
        return this.sqlQuery.useConnection {
            val sqlKeywords = it.metaData.sqlKeywords.split(",")

            sqlKeywords.mapTo(mutableSetOf()) { keyword ->
                keyword.lowercase()
            }.apply {
                add("describe")
            }
        }!!
    }

    /**
     * 如果是SQL关键字,则添加反引号
     */
    val transformIfIsKeyword: KeywordHandleFunc by lazy {
        { keyword ->
            if (sqlKeywordSet.contains(keyword.lowercase())) {
                val quote = metadataQuery.currentDialectInstance.keywordQuote
                quote.first + keyword + quote.second
            } else {
                keyword
            }
        }
    }


    val style: KeywordHandleFunc by lazy {
        if (configFlyweight.sqlOutputStyle == SqlOutputStyle.UPPERCASE) {
            { lowerKeywords -> lowerKeywords.uppercase() }
        } else {
            { lowerKeywords -> lowerKeywords }
        }
    }
}