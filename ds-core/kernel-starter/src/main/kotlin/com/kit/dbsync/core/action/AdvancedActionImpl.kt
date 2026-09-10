package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.ConfigFlyweightImpl
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.interceptor.Interceptor
import com.kit.dbsync.core.config.interceptor.InterceptorContext
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.config.rule.impl.GroupRule
import com.kit.dbsync.core.config.rule.supplier.TableRuleSupplier
import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.gen.data.UseDiffData
import com.kit.dbsync.core.gen.data.internalManualDiffDataOverride
import com.kit.dbsync.core.gen.data.v2.internalFullDataOverride_v2
import com.kit.dbsync.core.gen.structure.internalDiffTableStructure
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.sync.internalSyncStructureAndData
import com.kit.dbsync.ext.usetable.RunUseTable
import com.kit.dbsync.ext.usetable.recursiveGenerateForBaseTableOperation
import java.io.Closeable
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Consumer

internal class AdvancedActionImpl internal constructor(
    instance: ConfigFlyweightImpl
) : AdvancedAction, Closeable {
    override val configFlyweight = instance

    /**
     * 创建表
     */
    @Deprecated("使用[channel]", ReplaceWith("Chain(tableName)", "com.kit.dbsync.core.gen.core.Chain"))
    override fun chain(tableName: String): Chain {
        return Chain(tableName)
    }

    private val channelMap = ConcurrentHashMap<String, SqlChannel>()


    /**
     * 收集sql生成数据
     */
    override fun channel(tableName: String): SqlChannel {
        return channelMap.computeIfAbsent(tableName.lowercase()){
            DefaultSqlChannel(it,configFlyweight)
        }
    }

    override fun close() {
        for (channel in channelMap.values) {
            if(channel is Closeable){
                channel.close()
            }
        }
    }

    //    /**
//     * 将chain产生的数据转换为sql结果输出
//     */
//    override fun output(chain: Chain, customGenMap: CustomGenMap?) {
//        if (chain.tableName.isBlank()) {
//            return
//        }
//        sqlResultOutputHelper.deal(
//            chain.tableName.lowercase(),
//            chain.toDealDataList,
//            customGenMap ?: emptyMap()
//        )
//    }

    /**
     * 查询表数据，进行全表数据覆盖
     */
    override fun fullDataOverride(tableName: String, diffContext: DiffContext?) {
        triggerInterceptor(tableName){interceptor, context ->
            interceptor.handleDataGen(context, GenerateMode.FULL)
        }?.also {
            return
        }
        return internalFullDataOverride_v2(configFlyweight, tableName, diffContext ?: DiffContext.DEFAULT,this.channel(tableName))
    }

    /**
     * 查询表数据，进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    override fun diffDataOverride(
        tableName: String,
        diffContext: DiffContext?
    ) {
        val sqlTemplate = this.configFlyweight.sqlTemplate
        val devTable = sqlTemplate.viewDevTable(tableName)
        // 0.先获取测试环境表,当不存在进行全表数据覆盖
        if (sqlTemplate.viewTable(Env.TEST, tableName) == null) {
            return this.fullDataOverride(tableName, diffContext)
        }
        triggerInterceptor(tableName){interceptor, context ->
            interceptor.handleDataGen(context, GenerateMode.DIFF)
        }?.also {
            return
        }


        val devDataFuture = CompletableFuture.supplyAsync({ sqlTemplate.queryTableData(Env.DEV, tableName) },configFlyweight.executor)
        val testDataFuture = CompletableFuture.supplyAsync({ sqlTemplate.queryTableData(Env.TEST, tableName) },configFlyweight.executor)
        CompletableFuture.allOf(devDataFuture, testDataFuture).join()
        val devData = devDataFuture.join()
        val testData = testDataFuture.join()
        // 上面已经是小写字段名的数据,无需再转换
        return internalManualDiffDataOverride(
            this.configFlyweight,
            devTable,
            devData,
            testData,
            diffContext ?: DiffContext.DEFAULT
        )
    }

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    override fun manualDiffDataOverride(
        table: Table,
        devData: Collection<TableRow>,
        diffContext: DiffContext?
    ): Chain {
        return this.manualDiffDataOverride(table, convertDataRowFieldToLower(devData), emptyList(), diffContext)
    }

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    override fun manualDiffDataOverride(
        table: Table,
        devData: Collection<TableRow>,
        testData: Collection<TableRow>,
        diffContext: DiffContext?
    ): Chain {
        return internalManualDiffDataOverride(
            this.configFlyweight, table,
            convertDataRowFieldToLower(devData),
            convertDataRowFieldToLower(testData), diffContext ?: DiffContext.DEFAULT
        )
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
    override fun diffTableStructure(tableName: String){
        val sqlTemplate = this.configFlyweight.sqlTemplate
        val devTable = requireNotNull(sqlTemplate.viewTable(Env.DEV, tableName)) {
            "开发库不存在${tableName}表，无法进行后续操作!"
        }
        triggerInterceptor(tableName){interceptor, context ->
            interceptor.handleDataGen(context, GenerateMode.DIFF)
        }?.also {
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
    ){
        internalDiffTableStructure(this.channel(devTable.tableName),devTable, testTable)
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
        recursiveGenerateForBaseTableOperation(this,run, env, mode)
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
        recursiveGenerateForBaseTableOperation(this,run, env, mode)
    }


    /**
     * 触发拦截器操作
     */
    private inline fun triggerInterceptor(tableName: String,block: (interceptor: Interceptor,context: InterceptorContext) -> Boolean): Chain?{
        val usedInterceptorList = this.configFlyweight.getValidUsedInterceptorList(tableName)
        usedInterceptorList.forEach {
            val context = InterceptorContext(tableName,it.attrs,this)
            val doneFlag = block(it.interceptor, context)
            if(doneFlag){
                return Chain.EMPTY_CHAIN
            }
        }
        return null
    }

}

/**
 * 将行数据的字段名转小写返回
 */
private fun convertDataRowFieldToLower(data: Collection<TableRow>): Collection<TableRow> {
    return data.map {
        val tableRow = TableRow(it.tableRef)
        it.forEach { (key, value) ->
            tableRow[key.lowercase()] = value
        }
        tableRow
    }
}


/**
 * 获取所有分组规则
 */
private fun resolveGroupRule(
    tableRuleSupplier: TableRuleSupplier
): Set<String> {
    // 查询所有规则
    val groupRuleList = tableRuleSupplier.supplyRules(GroupRule::class)
    if (groupRuleList.isEmpty()) {
        return emptySet()
    }
    check(groupRuleList.size == 1) {
        "一张表同时只能有一个GroupRule或RelationRule,且二者不能同时存在"
    }
    return groupRuleList.first().lowercaseColumns.toSet()
}