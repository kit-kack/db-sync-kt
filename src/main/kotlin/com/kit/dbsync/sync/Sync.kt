// Created by kitkack on 2025/7/8.
package com.kit.dbsync.sync

import com.kit.dbsync.config.Magics
import com.kit.dbsync.config.SqlTemplate
import com.kit.dbsync.data.diffDataOverride
import com.kit.dbsync.data.fullDataOverride
import com.kit.dbsync.log.log
import com.kit.dbsync.structure.diffTableStructure
import com.kit.dbsync.utils.asBoolean
import java.util.concurrent.CompletableFuture
import java.util.concurrent.atomic.AtomicInteger

/**
 * 同步配置文件中的表结构和数据
 */
fun SqlTemplate.syncStructureAndData(){
    val fileWriter = configFlyweight.fileWriter
    fileWriter.resetLatest()

    val isFullTableDataSync = "full" == this.configFlyweight.genConfig["table-data-sync"]
    val isOnlyUpdateDiffValue = "diff" == this.configFlyweight.genConfig["update-statement"]

    val totalDataCount = configFlyweight.dataTableList.size
    val totalStructureCount = configFlyweight.structTableList.size
    val residueDataCount = AtomicInteger(0)
    val residueStructureCount =  AtomicInteger(0)

    this.sync({tableName ->
        fileWriter.write(tableName, diffTableStructure(tableName))
        log("比较表结构完成(${residueStructureCount.incrementAndGet()}/${totalStructureCount})：${tableName}")
    },{ (tableName, property) ->
        val finalFullTableDataSync = when (property) {
            Magics.FULL -> true
            Magics.DIFF -> false
            else -> isFullTableDataSync
        }

        val sqlResults = if (finalFullTableDataSync) {
            this.fullDataOverride(tableName)
        } else {
            this.diffDataOverride(tableName, isOnlyUpdateDiffValue)
        }
        fileWriter.write(tableName, sqlResults)
        log("比较表数据完成(${residueDataCount.incrementAndGet()}/${totalDataCount})：${tableName}")
    })

    fileWriter.close()
}

private fun SqlTemplate.sync(structure: (tableName: String)-> Unit, data: (entry: Map.Entry<String, Any?>) -> Unit){
    val asyncEnabled = this.configFlyweight.genConfig["async-enabled"].asBoolean() == true
    if(asyncEnabled){
        CompletableFuture.allOf(
            CompletableFuture.runAsync {
                configFlyweight.structTableList.keys.parallelStream().forEach {
                    structure(it)
                }
            },
            CompletableFuture.runAsync {
                configFlyweight.dataTableList.entries.parallelStream().forEach {
                    data(it)
                }
            }
        ).join()
    }else{
        configFlyweight.structTableList.keys.forEach {
            structure(it)
        }
        configFlyweight.dataTableList.entries.forEach {
            data(it)
        }
    }

}