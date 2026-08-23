package com.kit.dbsync.core.config

import cn.hutool.core.collection.ConcurrentHashSet
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.query.MetadataQuery
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.result.KeywordHandleFunc
import com.kit.dbsync.core.result.SqlOutputStyle
import com.kit.kitool.console.table.Tableful
import com.zaxxer.hikari.util.DriverDataSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.util.concurrent.ConcurrentHashMap
import kotlin.properties.Delegates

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
    val metadataQuery = MetadataQuery(sqlQuery, currentDialect, targetDialect,configFlyweight.executor)

    var finalSchema: String? = null

    var catalog: String? = null

    /**
     * 数据库主版本号
     */
    var dbMajorVersion by Delegates.notNull<Int>()

    /**
     * 数据库标识符存储模式
     */
    var dbIdentifierStoreMode by Delegates.notNull<IdentifierStoreMode>()

    init {
        this.sqlQuery.useConnection { conn ->
            this.catalog = conn.catalog
            this.finalSchema = this.schema ?: conn.schema

            val metaData = conn.metaData
            val dbName = metaData.databaseProductName
            val dbVersion = metaData.databaseProductVersion
            val dbMajorVersion = metaData.databaseMajorVersion
            this.dbMajorVersion = dbMajorVersion
            val dbMinorVersion = metaData.databaseMinorVersion
            val dbIdentifierStoreMode = if (metaData.storesUpperCaseIdentifiers()) {
                IdentifierStoreMode.UPPERCASE
            } else if (metaData.storesLowerCaseIdentifiers()) {
                IdentifierStoreMode.LOWERCASE
            } else {
                IdentifierStoreMode.ORIGINAL
            }
            this.dbIdentifierStoreMode = dbIdentifierStoreMode
            val output = Tableful.of()
                .buildTable(
                    Tableful.Row.of("Database Name", dbName),
                    Tableful.Row.of("Version", dbVersion),
                    Tableful.Row.of("Major Version", dbMajorVersion),
                    Tableful.Row.of("Minor Version", dbMinorVersion),
                    Tableful.Row.of("Identifier Store Mode", dbIdentifierStoreMode.name)
                ).endWithStr()
            configFlyweight.triggerEvent(LogEvent("${env.name}数据库信息:\n$output"))
        }
    }

    private val lowerTableCache = ConcurrentHashMap<String, Table>()
    private val notFoundTableCache = ConcurrentHashSet<String>()


    fun doLoadTableList(tableList: Collection<String>): List<Table> {

        val result = mutableListOf<Table>()
        val toBeLoadTableNameList = mutableSetOf<String>()

        // 首先去读取缓存
        for (tableName in tableList) {
            val lowercaseTableName = tableName.lowercase()
            if (this.lowerTableCache.containsKey(lowercaseTableName)) {
                result.add(this.lowerTableCache[lowercaseTableName]!!)
                continue
            }
            if (this.notFoundTableCache.contains(lowercaseTableName)) {
                continue
            }
            toBeLoadTableNameList.add(this.dbIdentifierStoreMode.convert(tableName))
        }

        // 然后去读取数据库
        if (toBeLoadTableNameList.isNotEmpty()) {
            val tableNameSpace = TableNameSpace(toBeLoadTableNameList.toList(), this.finalSchema, this.catalog)
            val loadedTableList = metadataQuery.resolveTableList(tableNameSpace)
            val notFoundTableNameSet = toBeLoadTableNameList.map { it.lowercase() }.toMutableSet()
            loadedTableList.forEach { table ->
                val lowercaseTableName = table.tableName.lowercase()
                this.lowerTableCache[lowercaseTableName] = table
                notFoundTableNameSet.remove(lowercaseTableName)
                result.add(table)
            }
            notFoundTableNameSet.forEach { notFoundTableName ->
                this.notFoundTableCache.add(notFoundTableName)
            }
        }
        return result
    }


    fun resolveTable(tableName: String): Table? {
        val result = this.doLoadTableList(listOf(tableName))
        return result.firstOrNull()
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