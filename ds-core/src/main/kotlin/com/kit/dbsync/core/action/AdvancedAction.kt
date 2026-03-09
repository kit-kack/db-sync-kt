package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.gen.core.SqlResultOutputHelper
import com.kit.dbsync.core.gen.result.builder.SqlBuilderCallback
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow

interface AdvancedAction {
    val configFlyweight: ConfigFlyweight

    /**
     * 创建表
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
}


typealias AdvancedActionBlock = AdvancedAction.() -> Unit

internal fun doAdvancedAction(configFlyweight: ConfigFlyweight, block: AdvancedActionBlock) {
    val sqlResultOutputHelper = SqlResultOutputHelper(configFlyweight)
    val advancedAction = AdvancedActionImpl(configFlyweight, sqlResultOutputHelper)
    block(advancedAction)
    // clean up
    sqlResultOutputHelper.finalOutputFilter()
}