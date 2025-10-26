// Created by kitkack on 2025/7/8.
package com.kit.dbsync.core.sync

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.rule.impl.GenerateMode
import com.kit.dbsync.core.config.rule.impl.GenerateRule
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.gen.data.diffDataOverride
import com.kit.dbsync.core.gen.data.fullDataOverride
import com.kit.dbsync.core.gen.structure.diffTableStructure
import com.kit.dbsync.core.utils.asBoolean
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentSkipListSet
import java.util.concurrent.atomic.AtomicInteger

/**
 * 同步配置文件中的表结构和数据
 */
fun SqlTemplate.syncStructureAndData(){
    val fileWriter = configFlyweight.fileWriter
    /**
     * 先刷新文件名标识,以及移除旧文件
     */
    fileWriter.resetLatest()
    // 全局是否全量生成
    val isFullTableDataSync = "full" == this.configFlyweight.genConfig["table-data-sync"]
    // 是否只更新差异列数据
    val isOnlyUpdateDiffValue = "diff" == this.configFlyweight.genConfig["update-statement"]

    val totalDataCount = configFlyweight.dataTableList.size
    val totalStructureCount = configFlyweight.structTableList.size
    // 剩余待处理的表数量
    val residueDataCount = AtomicInteger(0)
    val residueStructureCount =  AtomicInteger(0)

    this.sync(
        // 表结构处理
        { tableName ->
            checkInterrupt()
            configFlyweight.triggerEvent(SyncEvent.ofStructureStart(tableName,residueStructureCount.get(),totalStructureCount))
            checkInterrupt()
            fileWriter.write(tableName, diffTableStructure(tableName))
            checkInterrupt()
            configFlyweight.triggerEvent(SyncEvent.ofStructureEnd(tableName,residueStructureCount.incrementAndGet(),totalStructureCount))
            checkInterrupt()
        },
        // 表数据处理
        { tableName ->
            checkInterrupt()
            configFlyweight.triggerEvent(SyncEvent.ofDataStart(tableName,residueDataCount.get(),totalDataCount))
            // 获取GenerateRule
            checkInterrupt()
            val rule = this.configFlyweight.ruleResolver.getFirstMatchRule(tableName,GenerateRule::class)
            checkInterrupt()
            val finalFullTableDataSync = if(rule != null){
                rule.mode == GenerateMode.FULL
            } else {
                isFullTableDataSync
            }
            checkInterrupt()
            val sqlResults = if (finalFullTableDataSync) {
                this.fullDataOverride(tableName)
            } else {
                this.diffDataOverride(tableName, isOnlyUpdateDiffValue)
            }
            checkInterrupt()
            fileWriter.write(tableName, sqlResults)
            checkInterrupt()
            configFlyweight.triggerEvent(SyncEvent.ofDataEnd(tableName,residueDataCount.incrementAndGet(),totalDataCount))
            checkInterrupt()
        }
    )

    fileWriter.close()
}


internal val runningProfileSet = ConcurrentSkipListSet<String>()

private fun SqlTemplate.sync(structure: (tableName: String)-> Unit, data: (tableName: String) -> Unit){
    val asyncEnabled = this.configFlyweight.genConfig["async-enabled"].asBoolean() == true
    runningProfileSet.add(configFlyweight.profile)
    if(asyncEnabled){
        CompletableFuture.allOf(
            CompletableFuture.runAsync {
                configFlyweight.structTableList.parallelStream().forEach {
                    structure(it)
                }
            },
            CompletableFuture.runAsync {
                configFlyweight.dataTableList.parallelStream().forEach {
                    data(it)
                }
            }
        ).join()
    }else{
        configFlyweight.structTableList.forEach {
            structure(it)
        }
        configFlyweight.dataTableList.forEach {
            data(it)
        }
    }
    runningProfileSet.remove(configFlyweight.profile)
}
private fun SqlTemplate.checkInterrupt(){
    if(Thread.currentThread().isInterrupted || !runningProfileSet.contains(configFlyweight.profile)){
        error("请求中断")
    }
}