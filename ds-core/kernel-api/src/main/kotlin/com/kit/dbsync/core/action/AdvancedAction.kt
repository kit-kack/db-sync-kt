package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.gen.data.UseDiffData
import com.kit.dbsync.core.gen.data.loader.DataLoader
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.ext.usetable.RunUseTable
import java.util.function.Consumer

interface AdvancedAction {
    val configFlyweight: ConfigFlyweight



    /**
     * 收集sql生成数据
     * @param genMap 拦截底层SqlType输出转换sql
     * @param record 是否被AdvancedAction记录，后续统一关闭SqlChannel
     */
    fun channel(tableName: String,
                outputGroupSupport: Boolean = false,
                genMap: CustomGenMap? = null,
                record: Boolean = true): SqlChannel


    /**
     * 获取 schema 对象命名空间（@sequence / @view / @function / @procedure / @trigger）专用的 [SqlChannel]。
     * namespace 在 channel 内固定，收集到的语句按该 namespace 生成并写入存储（不占用表 channel）。
     */
    fun objectSqlChannel(namespace: String): SqlChannel



    /**
     * 查询表数据，进行全表数据覆盖
     * @param diffContext 对比上下文
     */
    fun fullDataOverride(tableName: String, diffContext: DiffContext? = null)

    /**
     * 查询表数据，进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    fun diffDataOverride(tableName: String, diffContext: DiffContext? = null)

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    fun manualDiffDataOverride(table: Table, devDataLoader: DataLoader, diffContext: DiffContext? = null)

    /**
     * 根据提供的数据，手动进行差异数据覆盖
     * @param diffContext 对比上下文
     */
    fun manualDiffDataOverride(
        table: Table,
        devDataLoader: DataLoader,
        testDataLoader: DataLoader,
        diffContext: DiffContext? = null
    )

    /**
     * 构建指定表的编程式差异覆盖API，链式设置查询、主键、忽略列等后调用`done()`输出SQL
     */
    fun useDiffData(tableName: String): UseDiffData

    /**
     * 查询表结构，差异生成ddl语句
     */
    fun diffTableStructure(tableName: String)

    /**
     * 手动提供表结构，差异生成ddl语句
     */
    fun manualDiffTableStructure(devTable: Table, testTable: Table?)

    /**
     * 按 generate.structure-diff-items 对比当前 schema 下的触发器 / 函数 / 存储过程 / 视图 / 序列（不含表结构）并生成 DDL。
     * 默认空实现，第三方实现无需修改。
     */
    fun diffSchemaObjects() {}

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
