package com.kit.dbsync.core.config.table

import com.kit.dbsync.core.config.DatasourceHolder
import com.kit.dbsync.core.config.interceptor.InterceptorUsage
import com.kit.dbsync.core.config.property.ConfigMap
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.utils.EnvHolder
import com.kit.dbsync.core.utils.asTrue
import com.kit.dbsync.core.utils.ifNotEmpty

private const val RULE_CONFIG_KEY = "rules"

private const val DATA_TABLE_KEY = "data"
private const val STRUCTURE_TABLE_KEY = "structure"
private const val CONF_TABLE_KEY = "conf"
private const val DYNAMIC_TABLE_KEY = "dynamic"
private const val INTERCEPTOR_CONFIG_KEY = "interceptor"


internal class ResolveTableListResult(
    val dataList: List<String>,
    val structList: List<String>,
    val allTableList: Set<String>,
    val ruleMap: Map<String, List<*>>,
    val useInterceptorMap: Map<String, List<InterceptorUsage>>,
)

/**
 * 解析配置文件中的表列表
 */
internal fun resolveTableList(
    config: ConfigMap,
    genConfig: ConfigMap,
    datasourceHolder: EnvHolder<DatasourceHolder>
): ResolveTableListResult {
    val dataList = linkedSetOf<String>()
    val structureList = linkedSetOf<String>()

    val disabledSet = linkedSetOf<String>()

    val ruleMap = mutableMapOf<String, List<*>>()
    val useInterceptorMap = mutableMapOf<String, List<InterceptorUsage>>()

    // conf 配置添加规则
    doResolveTableForGeneral(config, CONF_TABLE_KEY, disabledSet, ruleMap, useInterceptorMap)
    // dynamic
    doResolveTableForDynamic(config, dataList, structureList, ruleMap, useInterceptorMap)
    dataList.addAll(doResolveTableForGeneral(config, DATA_TABLE_KEY, disabledSet, ruleMap, useInterceptorMap))

    val enabledAutoCheckStructure = GenerateProperty.STRUCTURE_AUTO_CHECK.readBoolValue(genConfig)
    if (enabledAutoCheckStructure) {
        structureList.addAll(resolveAllDbTableNames(datasourceHolder, disabledSet))
    } else {
        structureList.addAll(doResolveTableForGeneral(config, STRUCTURE_TABLE_KEY, disabledSet, ruleMap, useInterceptorMap))
    }


    // 所有表结构数据
    val allTableSet = mutableSetOf<String>()
    allTableSet.addAll(dataList)
    allTableSet.addAll(structureList)


    return ResolveTableListResult(
        dataList.toList(),
        structureList.toList(),
        allTableSet,
        ruleMap,
        useInterceptorMap
    )
}

/**
 * 查询数据库当前schema下所有表名，排除禁用的表
 */
private fun resolveAllDbTableNames(
    datasourceHolder: EnvHolder<DatasourceHolder>,
    disabledSet: Set<String>
): List<String> {
    val allDbTables = datasourceHolder.dev.sqlQuery.useConnection { conn ->
        datasourceHolder.dev.metadataQuery.resolveAllLiteTable(conn, null)
    } ?: emptyList()
    return allDbTables
        .map { it.tableName.lowercase() }
        .filter { !disabledSet.contains(it) }
}


/**
 * 解析yml中的表配置
 */
private fun doResolveTableForGeneral(
    config: ConfigMap,
    tableProperty: String,
    disabledSet: MutableSet<String>,
    ruleMap: MutableMap<String, List<*>>? = null,
    useInterceptorMap: MutableMap<String, List<InterceptorUsage>>? = null
): List<String> {
    val tables = config[tableProperty] as List<*>?
    if (tables.isNullOrEmpty()) {
        return emptyList()
    }
    val tableSet = linkedSetOf<String>()
    for (table in tables) {
        var tableName: String? = null
        if (table is String) {
            tableName = table.lowercase()
            if (disabledSet.contains(tableName)) {
                continue
            }
        } else if (table is Map<*, *>) {
            val entry = table.entries.first()
            tableName = (entry.key as String).lowercase()
            if (disabledSet.contains(tableName)) {
                continue
            }

            val config = entry.value
            if (config is Map<*, *>) {
                // 解析disabled
                val disabledProps = config[DYNAMIC_DISABLED_FIELD]
                if (disabledProps.asTrue()) {
                    disabledSet.add(tableName)
                    continue
                }
                // 解析[rule]
                val ruleTextList = config[RULE_CONFIG_KEY]
                if (ruleTextList is List<*>) {
                    ruleMap?.put(tableName, ruleTextList)
                }
                // 解析[interceptor]
                val interceptorTextList = config[INTERCEPTOR_CONFIG_KEY]
                if (interceptorTextList is List<*>) {
                    val interceptorUsages = parseInterceptorList(interceptorTextList)
                    if (interceptorUsages.isNotEmpty()) {
                        useInterceptorMap?.put(tableName, interceptorUsages)
                    }
                }
            }
        }
        if (tableName != null) {
            tableSet.add(tableName)
        }
    }

    return tableSet.toList()
}

/**
 * 解析yml中的interceptor配置
 */
private fun parseInterceptorList(interceptorTextList: List<*>): List<InterceptorUsage> {
    val result = mutableListOf<InterceptorUsage>()
    for (interceptorItem in interceptorTextList) {
        when (interceptorItem) {
            is String -> result.add(InterceptorUsage(interceptorItem.lowercase()))
            is Map<*, *> -> {
                for ((interceptorName, attrs) in interceptorItem) {
                    val parsedAttrs = when (attrs) {
                        is Map<*, *> -> attrs.entries.associate { it.key.toString() to it.value }
                        else -> emptyMap()
                    }
                    result.add(InterceptorUsage(interceptorName.toString().lowercase(), parsedAttrs))
                }
            }
        }
    }
    return result
}


private const val DYNAMIC_DATA_FIELD = "data"
private const val DYNAMIC_STRUCTURE_FIELD = "structure"
private const val DYNAMIC_DISABLED_FIELD = "disabled"
private const val DYNAMIC_CONF_FIELD = "conf"
private const val DYNAMIC_GROUP_FIELD = "group"

/**
 * 解析格式为 { tableName: {data: boolean, structure: boolean, disabled: boolean, rules: [...]}}
 */
@Suppress("UNCHECKED_CAST")
private fun doResolveTableForDynamic(
    config: ConfigMap,
    dataList: LinkedHashSet<String>,
    structureList: LinkedHashSet<String>,
    ruleMap: MutableMap<String, List<*>>? = null,
    useInterceptorMap: MutableMap<String, List<InterceptorUsage>>? = null
) {
    val map = config[DYNAMIC_TABLE_KEY] ?: return
    check(map is Map<*, *>) {
        DYNAMIC_TABLE_KEY + "要求为map格式"
    }

    val finalMap = map as Map<String, Any?>

    for ((key, property) in finalMap) {
        val finalTableName = key.lowercase()
        if (property !is Map<*, *>) {
            continue
        }
        val propertyMap = property as Map<String, Any?>

        val isDisabled = propertyMap[DYNAMIC_DISABLED_FIELD].asTrue()
        if (isDisabled) {
            continue
        }
        val isDataSupport = propertyMap[DYNAMIC_DATA_FIELD].asTrue()
        if (isDataSupport) {
            dataList.add(finalTableName)
        }

        val isStructureSupport = propertyMap[DYNAMIC_STRUCTURE_FIELD].asTrue()
        if (isStructureSupport) {
            structureList.add(finalTableName)
        }
        val conf = propertyMap[DYNAMIC_CONF_FIELD]
        if (conf is Map<*, *>) {
            val ruleTextList = conf[RULE_CONFIG_KEY]
            if (ruleTextList is List<*>) {
                ruleMap?.put(finalTableName, ruleTextList)
            }
            // 解析[interceptor]
            val interceptorTextList = conf[INTERCEPTOR_CONFIG_KEY]
            if (interceptorTextList is List<*>) {
                val interceptorUsages = parseInterceptorList(interceptorTextList)
                if (interceptorUsages.isNotEmpty()) {
                    useInterceptorMap?.put(finalTableName, interceptorUsages)
                }
            }
        }


    }

}

/**
 * 将dynamic配置转换为data、structure和conf配置
 */
@Suppress("UNCHECKED_CAST")
fun convertDynamicMapToGeneralList(dynamicMap: Map<*, *>): Map<String, Any?> {
    val dataList = mutableListOf<String>()
    val structureList = mutableListOf<String>()
    val confList = mutableListOf<Map<String, Map<String, Any?>>>()

    for ((key, property) in dynamicMap) {
        val finalTableName = key.toString()
        if (property !is Map<*, *>) {
            continue
        }
        val confMap = mutableMapOf<String, Any?>()

        val isDisabled = property[DYNAMIC_DISABLED_FIELD].asTrue()
        if (isDisabled) {
            confMap[DYNAMIC_DISABLED_FIELD] = true
        }

        val group = property[DYNAMIC_GROUP_FIELD]
        if (group != null) {
            confMap[DYNAMIC_GROUP_FIELD] = group
        }

        val isDataSupport = property[DYNAMIC_DATA_FIELD].asTrue()
        if (isDataSupport) {
            dataList.add(finalTableName)
        }

        val isStructureSupport = property[DYNAMIC_STRUCTURE_FIELD].asTrue()
        if (isStructureSupport) {
            structureList.add(finalTableName)
        }
        val conf = property[DYNAMIC_CONF_FIELD]
        if (conf is Map<*, *>) {
            confMap.putAll(conf as Map<String, Any?>)
        }

        if (confMap.isNotEmpty()) {
            confList.add(mapOf(finalTableName to confMap))
        }
    }
    val map = mutableMapOf<String, Any?>()
    dataList.ifNotEmpty {
        map[DATA_TABLE_KEY] = it
    }
    structureList.ifNotEmpty {
        map[STRUCTURE_TABLE_KEY] = it
    }
    confList.ifNotEmpty {
        map[CONF_TABLE_KEY] = it
    }

    return map
}


fun convertGeneralListToDynamicMap(config: Map<*, *>): Map<String, Any?> {
    val dynamicMap = mutableMapOf<String, MutableMap<String, Any?>>()

    // conf 配置添加规则
    doCollectTableForGeneral(config, CONF_TABLE_KEY, dynamicMap)
    doCollectTableForGeneral(config, DATA_TABLE_KEY, dynamicMap)
    doCollectTableForGeneral(config, STRUCTURE_TABLE_KEY, dynamicMap)

    return dynamicMap
}

/**
 * 解析yml中的表配置
 */
@Suppress("UNCHECKED_CAST")
private fun doCollectTableForGeneral(
    config: ConfigMap,
    tableProperty: String,
    dynamicMap: MutableMap<String, MutableMap<String, Any?>>
) {
    val tables = config[tableProperty] as List<*>?
    if (tables.isNullOrEmpty()) {
        return
    }

    for (table in tables) {
        if (table is String) {
            val tableName = table.lowercase()

            val map = dynamicMap.computeIfAbsent(tableName) {
                mutableMapOf()
            }
            if (DATA_TABLE_KEY == tableProperty) {
                map[DYNAMIC_DATA_FIELD] = true
            } else if (STRUCTURE_TABLE_KEY == tableProperty) {
                map[DYNAMIC_STRUCTURE_FIELD] = true
            }
        } else if (table is Map<*, *>) {
            val entry = table.entries.first()
            val tableName = (entry.key as String).lowercase()
            val map = dynamicMap.computeIfAbsent(tableName) {
                mutableMapOf()
            }
            if (DATA_TABLE_KEY == tableProperty) {
                map[DYNAMIC_DATA_FIELD] = true
            } else if (STRUCTURE_TABLE_KEY == tableProperty) {
                map[DYNAMIC_STRUCTURE_FIELD] = true
            }
            val config = entry.value
            if (config is Map<*, *>) {
                val confMap = map[DYNAMIC_CONF_FIELD].let {
                    if (it is MutableMap<*, *>) {
                        it as MutableMap<String, Any?>
                    } else {
                        mutableMapOf()
                    }
                }
                confMap.putAll(config as Map<String, Any?>)

                val isDisabled = confMap.remove(DYNAMIC_DISABLED_FIELD).asTrue()
                if (isDisabled) {
                    map[DYNAMIC_DISABLED_FIELD] = true
                }

                val group = confMap.remove(DYNAMIC_GROUP_FIELD)
                if (group != null) {
                    map[DYNAMIC_GROUP_FIELD] = group
                }

                map[DYNAMIC_CONF_FIELD] = confMap
            }
        }
    }
}