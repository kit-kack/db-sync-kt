package com.kit.dbsync.core.model.type

import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.utils.EmbedSpElPayload
import java.util.concurrent.ConcurrentHashMap

/**
 * 按运行实例隔离的类型映射解析器：内置资源为只读缓存，顶层 type-mapping 覆盖按 pair 合并后缓存。
 */
class TypeMappingResolver private constructor(
    private val overlay: Map<String, Map<String, Map<String, String>>>,
) {
    private val effectiveMappingCache = ConcurrentHashMap<String, Map<String, Any>>()

    fun convertType(columnType: TableColumnType, sourceDialect: String, targetDialect: String): String? {
        val pathKey = "$sourceDialect/$targetDialect.yml"
        val mapping = effectiveMappingCache.computeIfAbsent(pathKey) { loadEffectiveMapping(it) }
        return resolveRule(mapping, columnType)
    }

    private fun loadEffectiveMapping(pathKey: String): Map<String, Any> {
        val builtIn = TypeMappingHelper.loadTypeMapping(pathKey)
        val separatorIndex = pathKey.indexOf('/')
        if (separatorIndex <= 0) {
            return builtIn
        }
        val source = pathKey.substring(0, separatorIndex).lowercase()
        val target = pathKey.substring(separatorIndex + 1, pathKey.length - ".yml".length).lowercase()
        val pairOverlay = overlay[source]?.get(target)
        if (pairOverlay.isNullOrEmpty()) {
            return builtIn
        }
        val merged = LinkedHashMap<String, Any>(builtIn)
        pairOverlay.forEach { (typeName, template) ->
            merged[typeName] = compileRule(template)
        }
        return merged
    }

    companion object {
        /** 仅使用内置资源的默认解析器 */
        val BUILTIN: TypeMappingResolver = TypeMappingResolver(emptyMap())

        /**
         * 从有效配置的顶层 type-mapping 节点构建解析器；配置非法时抛 [IllegalArgumentException]。
         */
        fun fromConfig(config: Map<*, *>?): TypeMappingResolver {
            if (config.isNullOrEmpty()) {
                return BUILTIN
            }
            val normalized = TypeMappingValidator.normalize(config)
            if (normalized.isEmpty()) {
                return BUILTIN
            }
            return TypeMappingResolver(normalized)
        }
    }
}

private fun compileRule(template: String): Any {
    val value = template.trim()
    return if (value.contains("\${")) EmbedSpElPayload(value) else value
}

private fun resolveRule(typeMapping: Map<String, Any>, columnType: TableColumnType): String? {
    val rule = typeMapping[columnType.name.lowercase()]
    if (rule == null) {
        val anyRule = typeMapping[TYPE_MAPPING_ANY]
        if (anyRule == TYPE_MAPPING_ANY) {
            return columnType.realType ?: columnType.name
        }
    } else if (rule is String) {
        if (rule != TYPE_MAPPING_NOT_SUPPORT) {
            return rule
        }
    } else if (rule is EmbedSpElPayload) {
        return rule.resolve(columnType).trim()
    }
    return TableColumnType.NOT_SUPPORT
}
