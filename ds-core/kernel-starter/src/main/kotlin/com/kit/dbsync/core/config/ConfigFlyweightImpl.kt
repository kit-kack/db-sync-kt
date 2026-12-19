// Created by kitkack on 2026/8/29.
package com.kit.dbsync.core.config

import com.kit.dbsync.core.RunSqlCommand
import com.kit.dbsync.core.config.interceptor.InterceptorRegistrySupport
import com.kit.dbsync.core.config.property.ConfigMap
import com.kit.dbsync.core.config.property.CoreProperty
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.config.property.MetaProperty
import com.kit.dbsync.core.config.property.StructureDiffItem
import com.kit.dbsync.core.config.utils.configureDatasource
import com.kit.dbsync.core.config.utils.readDiffIgnoreColumns
import com.kit.dbsync.core.diff.DefaultDiffRecorderImpl
import com.kit.dbsync.core.diff.DiffSupport
import com.kit.dbsync.core.event.*
import com.kit.dbsync.core.gen.storage.SqlStorage
import com.kit.dbsync.core.model.type.TypeMappingResolver
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlOutputStyle
import com.kit.dbsync.core.utils.AttrHolder
import com.kit.dbsync.core.utils.EnvHolder
import org.springframework.expression.ExpressionParser
import org.springframework.expression.spel.standard.SpelExpressionParser
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.transaction.support.DefaultTransactionDefinition
import java.util.*
import java.util.concurrent.ConcurrentLinkedDeque
import java.util.concurrent.Executor
import java.util.concurrent.ForkJoinPool


/**
 * 配置共享类
 * @param profile 配置文件场景
 * @param config 数据配置
 */
class ConfigFlyweightImpl(
    override val profile: String,
    override val config: ConfigMap,
    private val eventDispatcher: DbEventDispatcher,
    override val expressionParser: ExpressionParser = SpelExpressionParser(),
    override val executor: Executor = ForkJoinPool.commonPool()
) : InterceptorRegistrySupport(),ConfigFlyweight {
    override val attrs = AttrHolder<ConfigFlyweight>()

    // =========================== type mapping ================================
    override val typeMappingConfig = CoreProperty.TYPE_MAPPING.readValue(config) ?: mapOf<String, Any?>()
    override val typeMappingResolver: TypeMappingResolver by lazy {
        TypeMappingResolver.fromConfig(typeMappingConfig)
    }

    // =========================== helper ================================
    override val datasourceHolder = EnvHolder.of(Env.DEV to Env.TEST) {
        configureDatasource(requireNotNull(CoreProperty.DATA_SOURCE.readValue(config)), it)
    }
    override val sqlTemplate = SqlTemplate(this)
    private val transactionManager =
        EnvHolder.of(datasourceHolder) {
            DataSourceTransactionManager(it.datasource)
        }

    @Volatile
    internal var sqlStorageDeque = ConcurrentLinkedDeque<SqlStorage>()

    // =========================== direct property access ================================
    override val genConfig = CoreProperty.GENERATE.readValue(config) ?: mapOf<String, Any?>()
    override val metaConfig = CoreProperty.META.readValue(config) ?: mapOf<String, Any?>()

    /**
     * 全局可视化差异采集器：由 meta.visual-diff-support / meta.visual-diff-data-count-limit 解析创建，
     * 启用时挂载到 attrs 供对比引擎记录；未启用时为 null。
     * 各 SqlStorage 在 init(diffRecorder) 中获取该采集器并自行处理报告输出等逻辑。
     */
    val visualDiffRecorder: DefaultDiffRecorderImpl? by lazy {
        if (!MetaProperty.resolveVisualDiffSupport(metaConfig)) return@lazy null
        DefaultDiffRecorderImpl(
            maxDetailRows = MetaProperty.resolveVisualDiffDataCountLimit(metaConfig)
        ).also {
            attrs[DiffSupport.RECORDER] = it
        }
    }

    override val globalLowerIgnoreDiffColumns = readDiffIgnoreColumns(genConfig)
    override val columnNameIgnoreCase =
        GenerateProperty.COLUMN_NAME_IGNORE_CASE.readBoolValue(genConfig, defaultValue = true)
    override val structureDiffItems = StructureDiffItem.resolve(genConfig)
    override val structureDiffDrop = GenerateProperty.STRUCTURE_DIFF_DROP.readBoolValue(genConfig)
    override val sqlOutputStyle by lazy {
        val style = GenerateProperty.SQL_OUTPUT_STYLE.readValue(this.genConfig)
        when (style) {
            "uppercase", "upper" -> SqlOutputStyle.UPPERCASE
            else -> SqlOutputStyle.LOWERCASE
        }
    }

    // =========================== execute ================================

    fun execute(command: RunSqlCommand) {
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
            this.triggerEvent(FinishEvent.INSTANCE)
        }
    }

    // =========================== event ================================

    internal val configFlyweightId: String = UUID.randomUUID().toString()
    /**
     * 触发事件
     */
    override fun triggerEvent(event: DbEvent) {
        event.configFlyweightId = this.configFlyweightId
        event.profile = this.profile
        this.eventDispatcher.dispatch(event)
    }


    // =========================== sqlGenerator ================================
    private val isIncludeSchema = GenerateProperty.INCLUDE_SCHEMA.readBoolValue(genConfig)
    /**
     * 这里使用测试环境的生成语法
     */
    override fun createSqlGenerator(lowercaseTableName: String): SqlGenerator {
        val holder = this.datasourceHolder.test
        val devHolder = this.datasourceHolder.dev
        val table = this.sqlTemplate.viewDevTable(lowercaseTableName)
        val sourceSqlGenerator = SqlGenerator(
            table = table,
            dialectInstance = devHolder.metadataQuery.currentDialectInstance,
            style = devHolder.style,
            transformIfIsKeyword = devHolder.transformIfIsKeyword,
            isIncludeSchema = isIncludeSchema,
            sqlOutputStyle = sqlOutputStyle,
        )
        return SqlGenerator(
            table = table,
            dialectInstance = holder.metadataQuery.currentDialectInstance,
            style = holder.style,
            transformIfIsKeyword = holder.transformIfIsKeyword,
            isIncludeSchema = isIncludeSchema,
            sqlOutputStyle = sqlOutputStyle,
            sourceSqlGenerator = sourceSqlGenerator,
        )
    }

}
