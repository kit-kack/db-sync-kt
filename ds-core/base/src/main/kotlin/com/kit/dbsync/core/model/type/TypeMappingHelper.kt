package com.kit.dbsync.core.model.type


import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.utils.EmbedSpElPayload
import com.kit.dbsync.core.utils.parseYamlToMap
import java.util.concurrent.ConcurrentHashMap


private const val NOT_SUPPORT_TYPE = "<not_support>"
private const val ANY_TYPE = "<any>"

/**
 * 类型转换助手类，用于将一种数据库的字段类型转换为另一种数据库的字段类型
 */
object TypeMappingHelper {

    private val typeMappingMap = ConcurrentHashMap<String, ConcurrentHashMap<String, Any>>()


    @Suppress("ConvertToStringTemplate")
    fun convertType(columnType: TableColumnType, sourceDialect: String, targetDialect: String): String? {
        val pathKey = sourceDialect + "/" + targetDialect + ".yml"
        val typeMapping = checkNotNull(loadTypeMapping(pathKey))
        val rule = typeMapping[columnType.name.lowercase()]
        if (rule == null) {
            // 查询 <ANY>
            val anyRule = typeMapping[ANY_TYPE]
            if (anyRule == ANY_TYPE) {
                return columnType.realType ?: columnType.name
            }
        } else if (rule is String) {
            if (rule != NOT_SUPPORT_TYPE) {
                return rule
            }
        } else if (rule is EmbedSpElPayload) {
            return rule.resolve(columnType).trim()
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
            val mapping = parseYamlToMap(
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
                    map[key] = EmbedSpElPayload(finalType)
                } else {
                    map[key] = finalType
                }
            }
            typeMappingMap[pathKey] = map
            return map
        }
    }

    /**
     * 读取内置映射的原始模板（已展开 @extend@ 继承），返回 类型名 -> 模板 文本，供校验/展示使用。
     */
    fun loadRawTypeMapping(pathKey: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val inputStream = TypeMappingHelper::class.java.classLoader.getResourceAsStream("type-mapping/${pathKey}")
        checkNotNull(inputStream) {
            "不支持的数据库类型映射关系: $pathKey"
        }
        val mapping = parseYamlToMap(inputStream.bufferedReader().readText())
        val extendsConfig = mapping["@extend@"]
        if (extendsConfig is String) {
            map.putAll(loadRawTypeMapping(extendsConfig))
        } else if (extendsConfig is List<*>) {
            for (item in extendsConfig) {
                if (item is String) {
                    map.putAll(loadRawTypeMapping(item))
                }
            }
        }
        for ((key, value) in mapping) {
            if (value is String) {
                map[key] = value.trim()
            }
        }
        return map
    }


}
