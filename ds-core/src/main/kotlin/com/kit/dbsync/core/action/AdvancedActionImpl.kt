package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.gen.core.SqlResultOutputHelper
import com.kit.dbsync.core.gen.data.internalFullDataOverride
import com.kit.dbsync.core.gen.data.internalManualDiffDataOverride
import com.kit.dbsync.core.gen.result.builder.SqlBuilderCallback
import com.kit.dbsync.core.gen.structure.internalDiffTableStructure
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.sync.internalSyncStructureAndData
import com.kit.dbsync.ext.script.ScriptContext
import com.kit.dbsync.ext.script.ScriptManager
import com.kit.dbsync.ext.usetable.RunUseTable
import com.kit.dbsync.ext.usetable.recursiveGenerateForRunUseTable
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CompletableFuture
import java.util.function.Consumer

internal class AdvancedActionImpl internal constructor(
    instance: ConfigFlyweight,
    private val sqlResultOutputHelper: SqlResultOutputHelper
) : AdvancedAction {
    override val configFlyweight = instance

    /**
     * 创建表
     */
    override fun chain(tableName: String): Chain {
        return Chain(tableName)
    }

    /**
     * 将chain产生的数据转换为sql结果输出
     */
    override fun output(chain: Chain, callback: SqlBuilderCallback?) {
        if (chain.tableName.isBlank()) {
            return
        }
        sqlResultOutputHelper.deal(chain.tableName.lowercase(), chain.toDealDataList, callback)
    }

    /**
     * 查询表数据，进行全表数据覆盖
     */
    override fun fullDataOverride(tableName: String): Chain {
        return internalFullDataOverride(configFlyweight, tableName)
    }

    /**
     * 查询表数据，进行差异数据覆盖
     * @param isConvertToInsertForUpdateSt update语句是否转换为delete+insert语句
     */
    override fun diffDataOverride(
        tableName: String,
        isConvertToInsertForUpdateSt: Boolean
    ): Chain {
        val sqlTemplate = this.configFlyweight.sqlTemplate
        val devTable = sqlTemplate.viewDevTable(tableName)
        // 0.先获取测试环境表,当不存在进行全表数据覆盖
        if (sqlTemplate.viewTable(Env.TEST, tableName) == null) {
            return this.fullDataOverride(tableName)
        }
        val devDataFuture = CompletableFuture.supplyAsync { sqlTemplate.queryTableData(Env.DEV, tableName) }
        val testDataFuture = CompletableFuture.supplyAsync { sqlTemplate.queryTableData(Env.TEST, tableName) }
        CompletableFuture.allOf(devDataFuture, testDataFuture).join()
        val devData = devDataFuture.join()
        val testData = testDataFuture.join()
        // 上面已经是小写字段名的数据,无需再转换
        return internalManualDiffDataOverride(
            this.configFlyweight,
            devTable,
            devData,
            testData,
            isConvertToInsertForUpdateSt
        )
    }

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     */
    override fun manualDiffDataOverride(
        table: Table,
        devData: List<TableRow>
    ): Chain {
        return this.manualDiffDataOverride(table, convertDataRowFieldToLower(devData), emptyList(), false)
    }

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     * @param isConvertToInsertForUpdateSt update语句是否转换为delete+insert语句
     */
    override fun manualDiffDataOverride(
        table: Table,
        devData: List<TableRow>,
        testData: List<TableRow>,
        isConvertToInsertForUpdateSt: Boolean
    ): Chain {
        return internalManualDiffDataOverride(
            this.configFlyweight, table,
            convertDataRowFieldToLower(devData),
            convertDataRowFieldToLower(testData), isConvertToInsertForUpdateSt
        )
    }

    /**
     * 查询表结构，差异生成ddl语句
     */
    override fun diffTableStructure(tableName: String): Chain {
        val sqlTemplate = this.configFlyweight.sqlTemplate
        val devTable = requireNotNull(sqlTemplate.viewTable(Env.DEV, tableName)) {
            "开发库不存在${tableName}表，无法进行后续操作!"
        }
        val testTable = sqlTemplate.viewTable(Env.TEST, tableName)
        return this.manualDiffTableStructure(devTable, testTable)
    }

    /**
     * 手动提供表结构，差异生成ddl语句
     */
    override fun manualDiffTableStructure(
        devTable: Table,
        testTable: Table?
    ): Chain {
        return internalDiffTableStructure(devTable, testTable)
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
        this.recursiveGenerateForRunUseTable(run.topMockTable, env, mode)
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
        this.recursiveGenerateForRunUseTable(run.topMockTable, env, mode)
    }

    /**
     * 执行kotlin脚本
     * @param script 脚本内容
     * @param attrs 变量
     * @param uniqueId 唯一标识,用于查找kotlin脚本编译缓存，不传则以[script]内容为标识
     */
    override fun executeKotlinScript(
        script: String,
        attrs: Map<String, Any?>,
        uniqueId: String?
    ) {
        // 构建context
        val context = ScriptContext(this, attrs)

        try {
            runBlocking {
                ScriptManager.evalScript(script, context, uniqueId)
            }
        } catch (e: Exception) {
            throw RuntimeException("执行脚本异常：${e.message}", e)
        }
    }

    /**
     * mock执行kotlin脚本
     */
    override fun mockExecuteKotlinScript(block: Consumer<ScriptContext>) {
        // 构建context
        val context = ScriptContext(this)
        block.accept(context)
    }
}

/**
 * 将行数据的字段名转小写返回
 */
private fun convertDataRowFieldToLower(data: List<TableRow>): List<TableRow> {
    return data.map {
        val tableRow = TableRow(it.tableRef)
        it.forEach { (key, value) ->
            tableRow[key.lowercase()] = value
        }
        tableRow
    }
}
