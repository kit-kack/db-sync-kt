// Created by kitkack on 2025/7/8.
package com.kit.dbsync.core.sync

import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.action.DiffContext
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.config.rule.impl.GenerateRule
import com.kit.dbsync.core.config.rule.impl.UpdateStatementMode
import com.kit.dbsync.core.config.triggerEvent
import java.util.concurrent.CompletableFuture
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
    // 全局是否全量生成
    val isFullTableDataSync = "full" == GenerateProperty.TABLE_DATA_SYNC.readValue(configFlyweight.genConfig)
    // 全局更新语句处理方式
    val globalUpdateStatementMode =
        UpdateStatementMode.parse(GenerateProperty.UPDATE_STATEMENT.readValue(configFlyweight.genConfig))
    val ruleResolver = configFlyweight.ruleResolver

    val totalDataCount = configFlyweight.dataTableList.size
    val totalStructureCount = configFlyweight.structTableList.size
    // 剩余待处理的表数量
    val residueDataCount = AtomicInteger(0)
    val residueStructureCount = AtomicInteger(0)

    multiSync(
        configFlyweight,
        // 表结构处理
        { tableName ->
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
        { tableName ->
            checkInterrupt()
            configFlyweight.triggerEvent(SyncEvent.ofDataStart(tableName, residueDataCount.get(), totalDataCount))
            // 获取GenerateRule
            checkInterrupt()
            val generateRules = configFlyweight.ruleResolver.getMatchRules(tableName, GenerateRule::class)
            checkInterrupt()
            val finalFullTableDataSync = if (generateRules.isNotEmpty()) {
                generateRules.first().mode == GenerateMode.FULL
            } else {
                isFullTableDataSync
            }
            checkInterrupt()
            advancedAction.output(
                if (finalFullTableDataSync) {
                    advancedAction.fullDataOverride(tableName)
                } else {
                    advancedAction.diffDataOverride(tableName, DiffContext().apply {
                        this.defaultUpdateStatementMode = globalUpdateStatementMode
                        this.tableRuleSupplier = ruleResolver.createTableRuleSupplier(tableName)
                    })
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
    configFlyweight: ConfigFlyweight,
    structure: (tableName: String) -> Unit,
    data: (tableName: String) -> Unit
) {
    val structFutures = configFlyweight.structTableList.map { item ->
        CompletableFuture.runAsync({ structure(item) }, configFlyweight.executor)
    }
    val dataFutures = configFlyweight.dataTableList.map { item ->
        CompletableFuture.runAsync({ data(item) }, configFlyweight.executor)
    }

    CompletableFuture.allOf(*(structFutures + dataFutures).toTypedArray()).join()
}