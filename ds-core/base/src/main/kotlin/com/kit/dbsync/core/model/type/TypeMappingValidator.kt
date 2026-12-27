package com.kit.dbsync.core.model.type

import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.utils.EmbedSpElPayload

internal const val TYPE_MAPPING_NOT_SUPPORT = "<not_support>"
internal const val TYPE_MAPPING_ANY = "<any>"
internal val TYPE_MAPPING_DIALECTS = setOf("mysql", "oracle", "postgresql", "kingbase", "oceanbase", "oceanbase_oracle", "sqlserver")

/**
 * 顶层 type-mapping 覆盖配置的校验与规范化。
 * 结构：源方言 -> 目标方言 -> 源类型名 -> 目标类型模板。
 */
object TypeMappingValidator {
    const val MAX_ENTRIES = 200
    const val MAX_KEY_LENGTH = 100
    const val MAX_TEMPLATE_LENGTH = 200

    private val SAMPLE_COLUMN_TYPES = listOf(
        TableColumnType("sample", 10, 2, 20, isAutoIncrement = false),
        TableColumnType("sample", 0, 0, 0, isAutoIncrement = true),
    )

    /**
     * 校验并规范化覆盖配置；校验失败抛 [IllegalArgumentException]，错误信息包含 pair/类型路径。
     */
    fun normalize(raw: Map<*, *>?): Map<String, Map<String, Map<String, String>>> {
        if (raw == null || raw.isEmpty()) {
            return emptyMap()
        }
        val errors = mutableListOf<String>()
        val result = linkedMapOf<String, MutableMap<String, MutableMap<String, String>>>()
        var entryCount = 0
        var entryCountExceeded = false

        for ((rawSource, rawTargetMap) in raw) {
            val source = rawSource?.toString()?.trim()?.lowercase()
            if (source.isNullOrEmpty() || source !in TYPE_MAPPING_DIALECTS) {
                errors += "不支持的源方言: ${rawSource}"
                continue
            }
            if (rawTargetMap !is Map<*, *>) {
                errors += "$source: 目标方言配置必须是映射"
                continue
            }
            val targetResult = result.getOrPut(source) { linkedMapOf() }
            for ((rawTarget, rawTypeMap) in rawTargetMap) {
                val target = rawTarget?.toString()?.trim()?.lowercase()
                if (target.isNullOrEmpty() || target !in TYPE_MAPPING_DIALECTS) {
                    errors += "$source: 不支持的目标方言: ${rawTarget}"
                    continue
                }
                if (rawTypeMap !is Map<*, *>) {
                    errors += "$source->$target: 类型映射配置必须是映射"
                    continue
                }
                val typeResult = targetResult.getOrPut(target) { linkedMapOf() }
                for ((rawType, rawTemplate) in rawTypeMap) {
                    val typeName = rawType?.toString()?.trim()?.lowercase()
                    if (typeName.isNullOrEmpty()) {
                        errors += "$source->$target: 类型名不能为空"
                        continue
                    }
                    if (typeName.length > MAX_KEY_LENGTH) {
                        errors += "$source->$target.${typeName.take(30)}...: 类型名长度不能超过 $MAX_KEY_LENGTH"
                        continue
                    }
                    if (typeResult.containsKey(typeName)) {
                        errors += "$source->$target.$typeName: 类型映射重复（忽略大小写后重复）"
                        continue
                    }
                    if (rawTemplate !is String) {
                        errors += "$source->$target.$typeName: 映射模板必须是字符串"
                        continue
                    }
                    val template = rawTemplate.trim()
                    if (template.isEmpty()) {
                        errors += "$source->$target.$typeName: 映射模板不能为空"
                        continue
                    }
                    if (template.length > MAX_TEMPLATE_LENGTH) {
                        errors += "$source->$target.$typeName: 映射模板长度不能超过 $MAX_TEMPLATE_LENGTH"
                        continue
                    }
                    entryCount++
                    if (entryCount > MAX_ENTRIES) {
                        if (!entryCountExceeded) {
                            entryCountExceeded = true
                            errors += "类型映射条目数不能超过 $MAX_ENTRIES"
                        }
                        continue
                    }
                    val templateError = validateTemplate(template)
                    if (templateError != null) {
                        errors += "$source->$target.$typeName: $templateError"
                        continue
                    }
                    typeResult[typeName] = template
                }
            }
        }

        if (errors.isNotEmpty()) {
            throw IllegalArgumentException("type-mapping 配置不合法: ${errors.joinToString("; ")}")
        }
        return result
            .mapValues { (_, targets) -> targets.filterValues { it.isNotEmpty() } }
            .filterValues { it.isNotEmpty() }
    }

    /**
     * 校验单个映射模板：编译并用样例列类型在受限上下文下求值。
     */
    fun validateTemplate(template: String): String? {
        if (template == TYPE_MAPPING_NOT_SUPPORT || template == TYPE_MAPPING_ANY) {
            return null
        }
        return try {
            val payload = EmbedSpElPayload(template)
            SAMPLE_COLUMN_TYPES.forEach { payload.resolve(it) }
            null
        } catch (e: Exception) {
            "表达式不合法或包含不允许的语法: ${e.message ?: e.javaClass.simpleName}"
        }
    }
}
