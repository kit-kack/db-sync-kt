// Created by kitkack on 2025/7/8.
package com.kit.dbsync.core.sync

import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.action.DiffContext
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.config.rule.impl.GenerateRule
import com.kit.dbsync.core.config.rule.impl.UpdateStatementMode
import com.kit.dbsync.core.config.table.TableConfAnalyzer
import com.kit.dbsync.core.event.SyncEvent
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger
import java.util.function.Consumer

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

    multiSync(
        tableConfAnalyzer = tableConfAnalyzer,
        executor = configFlyweight.executor,
        // 表结构处理
        structure = { tableName ->
            checkInterrupt()
            configFlyweight.triggerEvent(
                SyncEvent.ofStructureStart(
                    tableName,
                    residueStructureCount.get(),
                    totalStructureCount
                )
            )
            checkInterrupt()
            advancedAction.output(advancedAction.diffTableStructure(tableName))
            checkInterrupt()
            configFlyweight.triggerEvent(
                SyncEvent.ofStructureEnd(
                    tableName,
                    residueStructureCount.incrementAndGet(),
                    totalStructureCount
                )
            )
            checkInterrupt()
        },
        // 表数据处理
        data = { tableName ->
            checkInterrupt()
            configFlyweight.triggerEvent(SyncEvent.ofDataStart(tableName, residueDataCount.get(), totalDataCount))
            // 获取GenerateRule
            checkInterrupt()
            val generateRules = tableConfAnalyzer.supplyRules(tableName, GenerateRule::class)
            checkInterrupt()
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
            advancedAction.output(
                if (finalFullTableDataSync) {
                    advancedAction.fullDataOverride(tableName, diffContext)
                } else {
                    advancedAction.diffDataOverride(tableName, diffContext)
                }
            )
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
    )
}


private fun multiSync(
    tableConfAnalyzer: TableConfAnalyzer,
    executor: Executor,
    structure: (tableName: String) -> Unit,
    data: (tableName: String) -> Unit
) {
    val structFutures = tableConfAnalyzer.structureTableList.map { item ->
        CompletableFuture.runAsync({ structure(item) }, executor)
    }
    val dataFutures = tableConfAnalyzer.dataTableList.map { item ->
        CompletableFuture.runAsync({ data(item) }, executor)
    }

    CompletableFuture.allOf(*(structFutures + dataFutures).toTypedArray()).join()
}