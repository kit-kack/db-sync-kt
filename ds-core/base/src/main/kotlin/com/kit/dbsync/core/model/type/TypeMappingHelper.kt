package com.kit.dbsync.core.model.type


import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.utils.parseSyncYml
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Supplier


private const val NOT_SUPPORT_TYPE = "<NOT_SUPPORT>"
private const val ANY_TYPE = "<ANY>"


class TypeMappingHelper(private val targetDialectSupply: Supplier<String>) {

    private val typeMappingMap = ConcurrentHashMap<String, ConcurrentHashMap<String, Any>>()
    private val targetDialect: String by lazy {
        targetDialectSupply.get()
    }


    fun convertType(columnType: TableColumnType, sourceDialect: String): String? {
        // 获取测试环境 dialect
        return convertType(columnType, sourceDialect, targetDialect)
    }


    @Suppress("ConvertToStringTemplate")
    fun convertType(columnType: TableColumnType, sourceDialect: String, targetDialect: String): String? {
        val pathKey = sourceDialect + "/$" + targetDialect + ".yml"
        val typeMapping = checkNotNull(loadTypeMapping(pathKey))
        val rule = typeMapping[columnType.name.uppercase()]
        if (rule == null) {
            // 查询 <ANY>
            val anyRule = typeMapping[ANY_TYPE]
            if (anyRule == ANY_TYPE) {
                return columnType.name
            }
        } else if (rule is String) {
            if (rule != NOT_SUPPORT_TYPE) {
                return rule
            }
        } else if (rule is DynamicType) {
            return rule.ensureType(columnType)
        }
        // not support type
        return TableColumnType.NOT_SUPPORT
    }


    fun loadTypeMapping(pathKey: String): Map<String, Any> {
        if (typeMappingMap.containsKey(pathKey)) {
            return typeMappingMap[pathKey]!!
        }
        synchronized(this) {
            if (typeMappingMap.containsKey(pathKey)) {
                return typeMappingMap[pathKey]!!
            }
            val map = ConcurrentHashMap<String, Any>()
            // 去加载映射
            val inputStream = TypeMappingHelper::class.java.classLoader.getResourceAsStream("type-mapping/${pathKey}")
            checkNotNull(inputStream) {
                "不支持的数据库类型映射关系: $pathKey"
            }
            val mapping = parseSyncYml(
                inputStream.bufferedReader().readText()
            )
            val extendsConfig = mapping["@extend@"]
            if (extendsConfig is String) {
                map.putAll(loadTypeMapping(extendsConfig))
            } else if (extendsConfig is List<*>) {
                for (item in extendsConfig) {
                    if (item is String) {
                        map.putAll(loadTypeMapping(item))
                    }
                }
            }

            for ((key, value) in mapping) {
                if (value !is String) {
                    continue
                }
                val finalType = value.trim()
                if (finalType.contains($$"${")) {
                    map[key] = DynamicType(finalType)
                } else {
                    map[key] = finalType
                }
            }
            typeMappingMap[pathKey] = map
            return map
        }
    }


}