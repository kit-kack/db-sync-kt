package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.gen.result.builder.SqlBuilderCallback
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.ext.script.ScriptContext
import com.kit.dbsync.ext.usetable.RunUseTable
import java.util.function.Consumer

interface AdvancedAction {
    val configFlyweight: ConfigFlyweight

    /**
     * 创建chain，用于后续统一调用[output]方法收集sql生成数据
     */
    fun chain(tableName: String): Chain

    /**
     * 将chain产生的数据转换为sql结果输出
     */
    fun output(chain: Chain, callback: SqlBuilderCallback? = null)


    /**
     * 查询表数据，进行全表数据覆盖
     */
    fun fullDataOverride(tableName: String): Chain

    /**
     * 查询表数据，进行差异数据覆盖
     * @param isConvertToInsertForUpdateSt update语句是否转换为delete+insert语句
     */
    fun diffDataOverride(tableName: String, isConvertToInsertForUpdateSt: Boolean): Chain

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     */
    fun manualDiffDataOverride(table: Table, devData: List<TableRow>): Chain

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     * @param isConvertToInsertForUpdateSt update语句是否转换为delete+insert语句
     */
    fun manualDiffDataOverride(
        table: Table,
        devData: List<TableRow>,
        testData: List<TableRow>,
        isConvertToInsertForUpdateSt: Boolean
    ): Chain

    /**
     * 查询表结构，差异生成ddl语句
     */
    fun diffTableStructure(tableName: String): Chain

    /**
     * 手动提供表结构，差异生成ddl语句
     */
    fun manualDiffTableStructure(devTable: Table, testTable: Table?): Chain

    /**
     * 根据YAML配置同步数据和结构
     */
    fun syncStructureAndData(interrupt: Consumer<ConfigFlyweight>? = null)

    /**
     * 使用`useTable(...)`手动生成数据
     */
    fun runUseTable(env: Env = Env.DEV, mode: GenerateMode = GenerateMode.FULL, block: RunUseTable.() -> Unit)

    /**
     * `Java适配方法`
     *
     * 使用`useTable(...)`手动生成数据
     */
    fun runUseTable(env: Env = Env.DEV, mode: GenerateMode = GenerateMode.FULL, block: Consumer<RunUseTable>)


    /**
     * 执行kotlin脚本
     * @param script 脚本内容
     * @param attrs 变量
     * @param uniqueId 唯一标识,用于查找kotlin脚本编译缓存，不传则以[script]内容为标识
     */
    fun executeKotlinScript(script: String, attrs: Map<String, Any?>, uniqueId: String? = null)


    /**
     * mock执行kotlin脚本
     */
    fun mockExecuteKotlinScript(block: Consumer<ScriptContext>)
}


