// Created by kitkack on 2025/7/8.
package com.kit.dbsync.core.sync

import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.action.DiffContext
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.gen.structure.internalDiffSchemaObjects
import com.kit.dbsync.core.gen.structure.schemaObjectKindCount
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.config.rule.impl.GenerateRule
import com.kit.dbsync.core.config.rule.impl.UpdateStatementMode
import com.kit.dbsync.core.config.table.TableConfAnalyzer
import com.kit.dbsync.core.event.SyncEvent
import com.kit.dbsync.core.event.SchemaObjectSyncEvent
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger
import java.util.function.Consumer
import kotlin.experimental.and
import kotlin.experimental.or

/**
 * 同步配置文件中的表结构和数据
 * @param interrupt 用于检测中断，快速停止
 */
internal fun internalSyncStructureAndData(
    configFlyweight: ConfigFlyweight,
    advancedAction: AdvancedAction,
    interrupt: Consumer<ConfigFlyweight>?
) {
    val checkInterrupt = {
        interrupt?.accept(configFlyweight)
    }
    val tableConfAnalyzer = TableConfAnalyzer.load(configFlyweight)
    // 全局是否全量生成
    val isFullTableDataSync = "full" == GenerateProperty.TABLE_DATA_SYNC.readValue(configFlyweight.genConfig)
    // 全局更新语句处理方式
    val globalUpdateStatementMode =
        UpdateStatementMode.parse(GenerateProperty.UPDATE_STATEMENT.readValue(configFlyweight.genConfig))

    val totalDataCount = tableConfAnalyzer.dataTableList.size
    val totalStructureCount = tableConfAnalyzer.structureTableList.size
    // 剩余待处理的表数量
    val residueDataCount = AtomicInteger(0)
    val residueStructureCount = AtomicInteger(0)

    val diffItems = configFlyweight.structureDiffItems
    // 提前上报 schema 对象类型总数，前端从 0 开始展示“表数+对象数”的结构进度
    val objectKindCount = schemaObjectKindCount(diffItems)
    if (objectKindCount > 0) {
        configFlyweight.triggerEvent(SchemaObjectSyncEvent.ofInit(objectKindCount))
    }
    multiSync(
        tableConfAnalyzer = tableConfAnalyzer,
        executor = configFlyweight.executor,
        syncFunc = { tableName, data, structure ->
            checkInterrupt()
            if(structure){
                configFlyweight.triggerEvent(
                    SyncEvent.ofStructureStart(
                        tableName,
                        residueStructureCount.get(),
                        totalStructureCount
                    )
                )
                checkInterrupt()
                advancedAction.diffTableStructure(tableName)
                checkInterrupt()
                configFlyweight.triggerEvent(
                    SyncEvent.ofStructureEnd(
                        tableName,
                        residueStructureCount.incrementAndGet(),
                        totalStructureCount
                    )
                )
                checkInterrupt()
            }

            if(data){
                configFlyweight.triggerEvent(SyncEvent.ofDataStart(tableName, residueDataCount.get(), totalDataCount))
                checkInterrupt()
                // 获取GenerateRule
                val generateRules = tableConfAnalyzer.supplyRules(tableName, GenerateRule::class)
                val finalFullTableDataSync = if (generateRules.isNotEmpty()) {
                    generateRules.first().mode == GenerateMode.FULL
                } else {
                    isFullTableDataSync
                }
                checkInterrupt()
                val diffContext = DiffContext().apply {
                    this.defaultUpdateStatementMode = globalUpdateStatementMode
                    this.tableRuleSupplier = tableConfAnalyzer.createTableRuleSupplier(tableName)
                }
                if (finalFullTableDataSync) {
                    advancedAction.fullDataOverride(tableName, diffContext)
                } else {
                    advancedAction.diffDataOverride(tableName, diffContext)
                }
                checkInterrupt()
                configFlyweight.triggerEvent(
                    SyncEvent.ofDataEnd(
                        tableName,
                        residueDataCount.incrementAndGet(),
                        totalDataCount
                    )
                )
                checkInterrupt()
            }

        }
    )

    // schema 级对象（触发器 / 函数 / 存储过程 / 视图 / 序列）在表任务全部结束后单线程对比。
    // 是否对比由 generate.structure-diff-items 决定，与结构表清单无关；触发器的作用范围由传入的表清单限定
    internalDiffSchemaObjects(advancedAction, diffItems, tableConfAnalyzer.structureTableList)
}


private fun multiSync(
    tableConfAnalyzer: TableConfAnalyzer,
    executor: Executor,
    syncFunc: (tableName: String,data: Boolean, structure: Boolean) -> Unit
) {
    val tableScopeMap = mutableMapOf<String, Short>()
    tableConfAnalyzer.dataTableList.forEach {
        tableScopeMap[it] = 0x1
    }
    tableConfAnalyzer.structureTableList.forEach {
        tableScopeMap[it] = ( tableScopeMap[it] ?: 0) or 0x10
    }

    val futures = tableScopeMap.entries.map {
        val data = it.value and 0x1 > 0
        val structure = it.value and 0x10 > 0
        val tableName = it.key
        CompletableFuture.runAsync({ syncFunc(tableName,data,structure) },executor)
    }

    CompletableFuture.allOf(*futures.toTypedArray()).join()
}
