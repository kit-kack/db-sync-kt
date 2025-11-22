// Created by kitkack on 2025/7/5.
package com.kit.dbsync.core.config

import com.kit.dbsync.core.RunSqlCommand
import com.kit.dbsync.core.config.rule.RuleResolver
import com.kit.dbsync.core.config.rule.RuntimeTableRule
import com.kit.dbsync.core.event.DbEvent
import com.kit.dbsync.core.event.ErrorEvent
import com.kit.dbsync.core.event.FinishEvent
import com.kit.dbsync.core.event.LogEvent
import com.kit.dbsync.core.gen.core.SqlResultOutputHelper
import com.kit.dbsync.core.gen.storage.DefaultSqlStorage
import com.kit.dbsync.core.gen.storage.SqlStorage
import com.kit.dbsync.core.model.DatasourceHolder
import com.kit.kitool.common.StringUtils
import com.zaxxer.hikari.util.DriverDataSource
import org.springframework.context.ApplicationContext
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.DefaultTransactionDefinition
import java.util.Properties
import java.util.UUID
import kotlin.collections.ArrayDeque
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.Set
import kotlin.collections.asSequence
import kotlin.collections.emptyList
import kotlin.collections.emptySet
import kotlin.collections.first
import kotlin.collections.forEach
import kotlin.collections.get
import kotlin.collections.isNullOrEmpty
import kotlin.collections.linkedSetOf
import kotlin.collections.mapOf
import kotlin.collections.toList

/**
 * 配置共享类
 * @param profile 配置文件场景
 * @param config 数据配置
 */
@Suppress("unchecked_cast")
class ConfigFlyweight(
    val profile: String,
    val config: Map<String, Any>,
    dataSourceConfig: Map<String, Any>,
    val applicationContext: ApplicationContext,
    val runtimeTableRuleList: List<RuntimeTableRule>?
){
    internal var configLoaded: Boolean = false
    internal val configFlyweightId: String = UUID.randomUUID().toString()
    // datasourceHolder
    val devDatasourceHolder = configureDatasource( dataSourceConfig, Env.DEV)
    val testDatasourceHolder: DatasourceHolder = configureDatasource( dataSourceConfig,Env.TEST)


    // jdbc
    internal val jdbcTemplate  = SceneHolder(isJdbcUrlSame, arrayOf(devDatasourceHolder,testDatasourceHolder)){
        JdbcTemplate(it.datasource)
    }
    private val transactionManager = SceneHolder<_,PlatformTransactionManager>(isJdbcUrlSame,arrayOf(devDatasourceHolder,testDatasourceHolder)){
        DataSourceTransactionManager(it.datasource)
    }


    // utils
    val sqlTemplate = SqlTemplate(this)
    val ruleResolver = RuleResolver(sqlTemplate)
    @Volatile
    var sqlStorageDeque = ArrayDeque<SqlStorage>().also {
        it.addFirst(DefaultSqlStorage)
    }

    val sqlResultOutputHelper = SqlResultOutputHelper(this)


    val dataTableList = readTableList("data")
    val structTableList = readTableList("structure")
    init {
        // 支持conf配置
        readTableList("conf")
    }

    val genConfig = config["generate"] as Map<String, Any>
    val ignoreDiffColumns = readDiffIgnoreColumns()



    fun execute(command: RunSqlCommand){
        ruleResolver.finalResolve(runtimeTableRuleList)
        configLoaded = true
        // 提供外层事务包裹
        val statusHolder = SceneHolder(isJdbcUrlSame,transactionManager){
            it.getTransaction(DefaultTransactionDefinition())
        }

        try {
            command.execute(sqlTemplate)
            // 执行sqlStorage的close事件
            sqlStorageDeque.forEach {
                if(!it.isCloseTriggered){
                    it.close()
                }
            }
            this.triggerEvent(LogEvent("执行成功，提交"))
            transactionManager.executeAll(statusHolder){
                this.commit(it)
            }
        } catch (e: Exception) {
            this.triggerEvent(ErrorEvent("执行失败，回滚: ${e.stackTraceToString()}", throwable = e))
            transactionManager.executeAll(statusHolder){
                this.rollback(it)
            }
            throw RuntimeException(e)
        }finally {
            // 触发完成事件
            this.triggerEvent(FinishEvent())
        }
    }

}


internal val ConfigFlyweight.isJdbcUrlSame: Boolean
    get() = devDatasourceHolder.jdbcUrl == testDatasourceHolder.jdbcUrl


internal const val GEN_DIFF_IGNORE_COLUMNS_KEY = "diff-ignore-columns"

@Suppress("UNCHECKED_CAST")
private fun ConfigFlyweight.readDiffIgnoreColumns(): Set<String> {
    val list: List<String>? = this.genConfig[GEN_DIFF_IGNORE_COLUMNS_KEY]?.let {
        when(it){
            is String -> it.split(",").toList()
            is List<*> -> it
            else -> null
        } as List<String>?
    }

    return list?.asSequence()
        ?.map { StringUtils.toSmallCamelCase(it) }
        ?.toSet()
        ?: emptySet()
}



@Suppress("UNCHECKED_CAST")
private fun ConfigFlyweight.configureDatasource(datasourceConfig: Map<String,Any>, env: Env): DatasourceHolder {
    val base = datasourceConfig["base"] as? Map<String,Any> ?: mapOf()
    val target = datasourceConfig[env.name.lowercase()] as? Map<String,Any> ?: mapOf()

    val datasource = DriverDataSource(
        readDataSourceProperties("jdbcUrl",true,target,base),
        readDataSourceProperties("driverClassName",true,target,base),
        Properties(),
        readDataSourceProperties("username",true,target,base),
        readDataSourceProperties("password",true,target,base),
    )

    return DatasourceHolder(
        datasource,
        readDataSourceProperties("schema",false,target,base),
        readDataSourceProperties("jdbcUrl",true,target,base)!!,
        readDataSourceProperties("dialect",true,target,base)!!,
        env,
        this
    )

}


private fun readDataSourceProperties(key: String,required: Boolean,target: Map<String,Any>, base: Map<String,Any>): String? {
    val result = target[key] as? String ?: base[key] as? String
    check(!required || org.springframework.util.StringUtils.hasText(result)){
        "dataSource配置文件中缺少$key"
    }
    return result
}

const val RULE_CONFIG_KEY = "rules"

/**
 * 解析yml中的表配置
 */
internal fun ConfigFlyweight.readTableList(tableProperty: String): List<String>{
    val tables = config[tableProperty] as List<*>?
    if(tables.isNullOrEmpty()){
        return emptyList()
    }
    val tableSet = linkedSetOf<String>()
    tables.forEach {
        var tableName: String? = null
        if(it is String){
            tableName = it
        } else if(it is Map<*,*>){
            val entry = it.entries.first()
            tableName = (entry.key as String)

            val config = entry.value
            if(config is Map<*,*>){
                // 解析[rule]
                val ruleTextList = config[RULE_CONFIG_KEY]
                if(ruleTextList is List<*>){
                    ruleResolver.registerRule(tableName,ruleTextList)
                }
            }
        }
        // 判断表名重复
        if(tableName != null){
            val finalTableName = tableName.lowercase()
            check(!finalTableName.contains(RULE_CONFIG_KEY)){
                "${tableProperty}中重复列举了${tableName}表"
            }
            tableSet.add(finalTableName)
        }
    }

    return tableSet.toList()
}

/**
 * 触发事件
 */
internal fun ConfigFlyweight.triggerEvent(event: DbEvent){
    event.configFlyweightId = this.configFlyweightId
    event.profile = this.profile
    this.applicationContext.publishEvent(event)
}
