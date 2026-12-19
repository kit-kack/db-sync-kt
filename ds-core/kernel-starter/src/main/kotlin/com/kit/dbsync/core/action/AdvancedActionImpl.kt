package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.ConfigFlyweightImpl
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.interceptor.InterceptorContext
import com.kit.dbsync.core.config.rule.impl.FilterRule
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.config.rule.impl.withFilterRules
import com.kit.dbsync.core.diff.TableDataDiff
import com.kit.dbsync.core.diff.diffRecorderOrNull
import com.kit.dbsync.core.gen.data.UseDiffData
import com.kit.dbsync.core.gen.data.internalFullDataOverride
import com.kit.dbsync.core.gen.data.internalManualDiffDataOverride
import com.kit.dbsync.core.gen.data.loader.DataLoader
import com.kit.dbsync.core.gen.data.loader.DefaultDataLoader
import com.kit.dbsync.core.gen.data.loader.EmptyDataLoader
import com.kit.dbsync.core.gen.structure.internalDiffSchemaObjects
import com.kit.dbsync.core.gen.structure.internalDiffTableStructure
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.sync.internalSyncStructureAndData
import com.kit.dbsync.core.utils.useAll
import com.kit.dbsync.ext.usetable.RunUseTable
import com.kit.dbsync.ext.usetable.recursiveGenerateForBaseTableOperation
import java.io.Closeable
import java.util.function.Consumer

internal class AdvancedActionImpl internal constructor(
    instance: ConfigFlyweightImpl
) : AdvancedAction, Closeable {
    override val configFlyweight = instance

    private val sqlTemplate = this.configFlyweight.sqlTemplate

    private val channelList = mutableListOf<SqlChannel>()

    /**
     * 收集sql生成数据
     * @param genMap 拦截底层SqlType输出转换sql
     * @param record 是否被AdvancedAction记录，后续统一关闭SqlChannel
     */
    override fun channel(
        tableName: String,
        outputGroupSupport: Boolean,
        genMap: CustomGenMap?,
        record: Boolean
    ): DefaultSqlChannel {
        return DefaultSqlChannel(
            tableName.lowercase(),
            configFlyweight,
            genMap,
            outputGroupSupport
        ).apply {
            if (record) {
                channelList.add(this)
            }
        }
    }

    /**
     * schema 对象命名空间专用的 SqlChannel（namespace 在 channel 内固定，生成器由 channel 自行构造）
     */
    override fun objectSqlChannel(namespace: String): SqlChannel = ObjectSqlChannel(namespace, configFlyweight)


    override fun close() {
        for (channel in channelList) {
            if (channel is Closeable) {
                channel.close()
            }
        }
    }


    /**
     * 查询表数据，进行全表数据覆盖
     */
    override fun fullDataOverride(tableName: String, diffContext: DiffContext?) {
        doFullDataOverride(tableName, diffContext, "fullMode")
    }

    private fun doFullDataOverride(tableName: String, diffContext: DiffContext?, reason: String) {
        val devTable = sqlTemplate.viewDevTable(tableName)
        if (triggerInterceptorAndDone(tableName, true, GenerateMode.FULL)) {
            return
        }
        val finalDiffContext = diffContext ?: DiffContext.DEFAULT
        // 读取dev数据，按FilterRule在sql层面限定数据范围
        DefaultDataLoader.ofTableAllData(Env.DEV, devTable, configFlyweight).use { dataLoader ->
            val filteredDataLoader =
                dataLoader.withFilterRules(finalDiffContext.tableRuleSupplier.supplyRules(FilterRule::class))
            val count = this.channel(tableName, outputGroupSupport = false, genMap = diffContext?.genMap, record = false)
                .use {
                    internalFullDataOverride(finalDiffContext, filteredDataLoader, it)
                }
            configFlyweight.diffRecorderOrNull()?.recordData(
                tableName.lowercase(),
                TableDataDiff(
                    mode = "fullOverwrite",
                    compared = false,
                    reason = reason,
                    devRows = count,
                )
            )
        }
    }

    /**
     * 查询表数据，进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    override fun diffDataOverride(
        tableName: String,
        diffContext: DiffContext?
    ) {
        val devTable = sqlTemplate.viewDevTable(tableName)
        // 0.先获取测试环境表,当不存在进行全表数据覆盖
        if (sqlTemplate.viewTable(Env.TEST, tableName) == null) {
            return this.doFullDataOverride(tableName, diffContext, "targetTableMissing")
        }
        if (triggerInterceptorAndDone(tableName, true, GenerateMode.DIFF)) {
            return
        }

        val finalDiffContext = diffContext ?: DiffContext.DEFAULT
        useAll(
            DefaultDataLoader.ofTableAllData(Env.DEV, devTable, configFlyweight),
            DefaultDataLoader.ofTableAllData(Env.TEST, devTable, configFlyweight),

        ) { devDataLoader, testDataLoader ->
            // 按FilterRule在sql层面追加条件，两侧使用同一条件限定数据范围
            val filterRuleList = finalDiffContext.tableRuleSupplier.supplyRules(FilterRule::class)
            val filteredDevDataLoader = devDataLoader.withFilterRules(filterRuleList)
            val filteredTestDataLoader = testDataLoader.withFilterRules(filterRuleList)
            val count = (filteredDevDataLoader.count() + filteredTestDataLoader.count()) / 2

            this.channel(
                tableName,
                outputGroupSupport = count <= 10000,
                genMap = diffContext?.genMap, record = false
            ).use { channel ->
                internalManualDiffDataOverride(
                    this.configFlyweight,
                    devTable,
                    filteredDevDataLoader,
                    filteredTestDataLoader,
                    finalDiffContext,
                    channel
                )
            }
        }
    }

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    override fun manualDiffDataOverride(
        table: Table,
        devDataLoader: DataLoader,
        diffContext: DiffContext?
    ) {
        return this.manualDiffDataOverride(table, devDataLoader, EmptyDataLoader, diffContext)
    }

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    override fun manualDiffDataOverride(
        table: Table,
        devDataLoader: DataLoader,
        testDataLoader: DataLoader,
        diffContext: DiffContext?
    ) {
        val count = (devDataLoader.count() + testDataLoader.count()) / 2
        this.channel(
            table.tableName,
            outputGroupSupport = count > 10000,
            genMap = diffContext?.genMap, record = false
        )
            .use {
                internalManualDiffDataOverride(
                    this.configFlyweight,
                    table,
                    devDataLoader,
                    testDataLoader,
                    diffContext ?: DiffContext.DEFAULT,
                    it
                )
            }
    }

    /**
     * 构建指定表的编程式差异覆盖API，链式设置查询、主键、忽略列等后调用`done()`输出SQL
     */
    override fun useDiffData(tableName: String): UseDiffData {
        return UseDiffData(tableName.lowercase(), this)
    }

    /**
     * 查询表结构，差异生成ddl语句
     */
    override fun diffTableStructure(tableName: String) {
        val sqlTemplate = this.configFlyweight.sqlTemplate
        val devTable = requireNotNull(sqlTemplate.viewTable(Env.DEV, tableName)) {
            "开发库不存在${tableName}表，无法进行后续操作!"
        }
        if (triggerInterceptorAndDone(tableName, false, GenerateMode.DIFF)) {
            return
        }
        val testTable = sqlTemplate.viewTable(Env.TEST, tableName)
        this.manualDiffTableStructure(devTable, testTable)
    }

    /**
     * 手动提供表结构，差异生成ddl语句
     */
    override fun manualDiffTableStructure(
        devTable: Table,
        testTable: Table?
    ) {
        val ignoreColumnNameCase = this.configFlyweight.columnNameIgnoreCase
        val structureDiffItems = this.configFlyweight.structureDiffItems
        val devDialect = this.configFlyweight.datasourceHolder.dev.metadataQuery.currentDialectInstance
        val testDialect = this.configFlyweight.datasourceHolder.test.metadataQuery.currentDialectInstance
        // 跨方言时仅比较两端方言都支持的索引属性，避免来源方言私有属性被误判为差异
        val comparableIndexAttrKeys = devDialect.supportedIndexAttrs.map { it.key }.toSet()
            .intersect(testDialect.supportedIndexAttrs.map { it.key }.toSet())
        this.channel(devTable.tableName, outputGroupSupport = false, record = false)
            .use {
                internalDiffTableStructure(
                    it,
                    devTable,
                    testTable,
                    ignoreColumnNameCase,
                    structureDiffItems,
                    comparableIndexAttrKeys,
                    configFlyweight.diffRecorderOrNull(),
                )
            }

    }

    /**
     * 对比当前 schema 下的触发器 / 函数 / 存储过程 / 视图 / 序列并生成 DDL
     */
    override fun diffSchemaObjects() {
        internalDiffSchemaObjects(this, this.configFlyweight.structureDiffItems)
    }

    /**
     * 根据YAML配置同步数据和结构
     */
    override fun syncStructureAndData(interrupt: Consumer<ConfigFlyweight>?) {
        internalSyncStructureAndData(this.configFlyweight, this, interrupt)
    }

    /**
     * 使用`useTable(...)`手动生成数据
     */
    override fun runUseTable(
        env: Env,
        mode: GenerateMode,
        block: RunUseTable.() -> Unit
    ) {
        val run = RunUseTable()
        run.block()
        recursiveGenerateForBaseTableOperation(this, run, env, mode)
    }

    /**
     * 使用`useTable(...)`手动生成数据
     */
    override fun runUseTable(
        env: Env,
        mode: GenerateMode,
        block: Consumer<RunUseTable>
    ) {
        val run = RunUseTable()
        block.accept(run)
        recursiveGenerateForBaseTableOperation(this, run, env, mode)
    }


    /**
     * 触发拦截器操作
     */
    private fun triggerInterceptorAndDone(tableName: String, isDataOperation: Boolean, mode: GenerateMode): Boolean {
        val usedInterceptorList = this.configFlyweight.getValidUsedInterceptorList(tableName)
        usedInterceptorList.forEach {
            val context = InterceptorContext(tableName, it.attrs, this)
            val doneFlag = if (isDataOperation) {
                it.interceptor.handleDataGen(context, mode)
            } else {
                it.interceptor.handleStructureGen(context, mode)
            }
            if (doneFlag) {
                configFlyweight.diffRecorderOrNull()?.recordCustomHandled(
                    tableName.lowercase(),
                    phase = if (isDataOperation) "data:${mode.name}" else "structure:${mode.name}",
                    interceptor = it.interceptorName,
                )
                return true
            }
        }
        return false
    }

}
