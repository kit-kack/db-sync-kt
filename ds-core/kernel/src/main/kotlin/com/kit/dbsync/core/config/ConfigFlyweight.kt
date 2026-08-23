// Created by kitkack on 2025/7/5.
package com.kit.dbsync.core.config

import com.kit.dbsync.core.RunSqlCommand
import com.kit.dbsync.core.config.interceptor.InterceptorRegistrySupport
import com.kit.dbsync.core.config.property.ConfigMap
import com.kit.dbsync.core.config.property.CoreProperty
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.config.rule.RuleResolver
import com.kit.dbsync.core.config.utils.configureDatasource
import com.kit.dbsync.core.config.utils.readDiffIgnoreColumns
import com.kit.dbsync.core.config.utils.resolveTableList
import com.kit.dbsync.core.event.*
import com.kit.dbsync.core.gen.storage.SqlStorage
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlOutputStyle
import com.kit.dbsync.core.utils.EnvHolder
import org.springframework.expression.ExpressionParser
import org.springframework.expression.spel.standard.SpelExpressionParser
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.transaction.support.DefaultTransactionDefinition
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.ForkJoinPool
import kotlin.collections.ArrayDeque


/**
 * 配置共享类
 * @param profile 配置文件场景
 * @param config 数据配置
 */
class ConfigFlyweight(
    val profile: String,
    val config: ConfigMap,
    val eventDispatcher: DbEventDispatcher,
    val expressionParser: ExpressionParser = SpelExpressionParser(),
    val executor: Executor = ForkJoinPool.commonPool()
) : InterceptorRegistrySupport() {
    @Volatile
    internal var configLoaded: Boolean = false
    internal val configFlyweightId: String = UUID.randomUUID().toString()

    // datasourceHolder
    val datasourceHolder = EnvHolder.of(Env.DEV to Env.TEST) {
        configureDatasource(requireNotNull(CoreProperty.DATA_SOURCE.readValue(config)), it)
    }
    val sqlTemplate = SqlTemplate(this)
    private val transactionManager =
        EnvHolder.of(datasourceHolder) {
            DataSourceTransactionManager(it.datasource)
        }


    // utils
    val ruleResolver = RuleResolver(sqlTemplate)


    @Volatile
    internal var sqlStorageDeque = ArrayDeque<SqlStorage>()

    val genConfig = CoreProperty.GENERATE.readValue(config) ?: mapOf<String, Any?>()
    val metaConfig = CoreProperty.META.readValue(config) ?: mapOf<String, Any?>()

    private val result = resolveTableList(config, genConfig, datasourceHolder)
    val dataTableList = result.dataList
    val structTableList = result.structList
    val useInterceptorMap = result.useInterceptorMap


    val lowerIgnoreDiffColumns = readDiffIgnoreColumns(genConfig)
    val sqlOutputStyle by lazy {
        val style = GenerateProperty.SQL_OUTPUT_STYLE.readValue(this.genConfig)
        when (style) {
            "uppercase", "upper" -> SqlOutputStyle.UPPERCASE
            else -> SqlOutputStyle.LOWERCASE
        }
    }
    private val isIncludeSchema = GenerateProperty.INCLUDE_SCHEMA.readBoolValue(genConfig)
    private val supportBatchInsert = GenerateProperty.SUPPORT_BATCH_INSERT.readBoolValue(genConfig)
    private val batchInsertSize = GenerateProperty.BATCH_INSERT_SIZE.readValue(genConfig) ?: 10
    /**
     * 这里使用测试环境的生成语法
     */
    fun createSqlGenerator(lowercaseTableName: String): SqlGenerator {
        val holder = this.datasourceHolder.test
        return SqlGenerator(
            table = this.sqlTemplate.viewDevTable(lowercaseTableName),
            dialectInstance = holder.metadataQuery.currentDialectInstance,
            style = holder.style,
            transformIfIsKeyword = holder.transformIfIsKeyword,
            isIncludeSchema,
            sqlOutputStyle = sqlOutputStyle,
            supportBatchInsert,
            batchInsertSize
        )
    }



    fun execute(command: RunSqlCommand) {
        // 1.first load all table structure
        datasourceHolder.executeAllConcurrently(this.executor) {
            this.doLoadTableList(result.allTableList)
        }
        // 2.resolve all rule
        ruleResolver.finalResolve(result.ruleMap)
        configLoaded = true

        // 3. start execute command
        // 提供外层事务包裹
        val statusHolder = EnvHolder.of(transactionManager) {
            it.getTransaction(DefaultTransactionDefinition().apply {
                isReadOnly = true
            })
        }
        try {
            command.execute(sqlTemplate)
            // 执行sqlStorage的close事件
            sqlStorageDeque.forEach {
                it.doCloseOnce()
            }
            this.triggerEvent(LogEvent("执行成功，提交"))
            transactionManager.executeAll(statusHolder) {
                this.commit(it)
            }
        } catch (e: Exception) {
            this.triggerEvent(ErrorEvent("执行失败，回滚: ${e.message}", throwable = e))
            transactionManager.executeAll(statusHolder) {
                this.rollback(it)
            }
            throw RuntimeException(e)
        } finally {
            // 触发完成事件
            this.triggerEvent(FinishEvent())
        }
    }

}


/**
 * 触发事件
 */
internal fun ConfigFlyweight.triggerEvent(event: DbEvent) {
    event.configFlyweightId = this.configFlyweightId
    event.profile = this.profile
    this.eventDispatcher.dispatch(event)
}

