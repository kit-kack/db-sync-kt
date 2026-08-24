package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.gen.core.CustomGenMap
import com.kit.dbsync.core.gen.data.UseDiffData
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.builder.SqlBuilderCallback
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
    fun output(chain: Chain, customGenMap: CustomGenMap? = null, callback: SqlBuilderCallback? = null)


    /**
     * 查询表数据，进行全表数据覆盖
     * @param diffContext 对比上下文
     */
    fun fullDataOverride(tableName: String, diffContext: DiffContext? = null): Chain

    /**
     * 查询表数据，进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    fun diffDataOverride(tableName: String, diffContext: DiffContext? = null): Chain

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    fun manualDiffDataOverride(table: Table, devData: Collection<TableRow>, diffContext: DiffContext? = null): Chain

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    fun manualDiffDataOverride(
        table: Table,
        devData: Collection<TableRow>,
        testData: Collection<TableRow>,
        diffContext: DiffContext? = null
    ): Chain

    /**
     * 构建指定表的编程式差异覆盖API，链式设置查询、主键、忽略列等后调用`done()`输出SQL
     */
    fun useDiffData(tableName: String): UseDiffData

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
}


