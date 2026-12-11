// Created by kitkack on 2026/8/23.
package com.kit.dbsync.core.config.table

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.ConfigFlyweightImpl
import com.kit.dbsync.core.config.rule.RuleResolver
import com.kit.dbsync.core.gen.structure.StructureExecutionOrder
import com.kit.dbsync.core.utils.Lookup

private val TABLE_CONF_ANALYZER_HOLDER_KEY = Lookup<ConfigFlyweight, TableConfAnalyzer>()

class TableConfAnalyzer(private val configFlyweight: ConfigFlyweight) : RuleResolver(configFlyweight.sqlTemplate) {
    val dataTableList = linkedSetOf<String>()
    val structureTableList = linkedSetOf<String>()


    private fun init() {
        val result =
            resolveTableList(configFlyweight.config, configFlyweight.genConfig, configFlyweight.datasourceHolder)
        this.dataTableList.addAll(result.dataList)
        this.structureTableList.addAll(result.structList)

        // load table structure to resolve rule in advance
        configFlyweight.datasourceHolder.executeAllConcurrently(configFlyweight.executor) {
            this.doLoadTableList(result.allTableList)
        }

        // ruleMap
        this.registerRules(result.ruleMap)

        // interceptor
        if (configFlyweight is ConfigFlyweightImpl) {
            for ((lowercaseTableName, usageList) in result.useInterceptorMap) {
                configFlyweight.registerInterceptorUsageList(lowercaseTableName, usageList)
            }
        }
    }


    companion object {
        fun load(configFlyweight: ConfigFlyweight): TableConfAnalyzer {
            val analyzer = configFlyweight.attrs.computeIfAbsent(TABLE_CONF_ANALYZER_HOLDER_KEY) {
                TableConfAnalyzer(configFlyweight).also {
                    it.init()
                }
            }
            // 表间建表拓扑序（父先子后），供存储合并阶段排序 DDL 命名空间。
            // 放在 computeIfAbsent 之外写入 attrs：CHM 不允许在映射函数里修改同一个 map（同 bin 会抛 Recursive update）；
            if (analyzer.structureTableList.isNotEmpty()) {
                StructureExecutionOrder.compute(configFlyweight, analyzer.structureTableList)
            }
            return analyzer
        }
    }
}
