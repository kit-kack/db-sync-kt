package com.kit.dbsync.core.model.type

import com.kit.dbsync.core.model.TableColumnType
import org.springframework.expression.Expression
import org.springframework.expression.spel.standard.SpelExpressionParser
import java.util.regex.Pattern

/**
 * 动态类型示例: DECIMAL(${size_precision}, ${scale})
 */
class DynamicType(val typeStr: String) {
    private val pureTextOrElList by lazy {
        parseTypeDesc(typeStr)
    }

    fun ensureType(columnType: TableColumnType): String {
        return pureTextOrElList.joinToString("") {
            when (it) {
                is String -> it
                is Expression -> it.getValue(columnType).toString()
                else -> throw IllegalArgumentException("unsupported type: $it")
            }
        }
    }
}

private val typeStrPattern = Pattern.compile("\\$\\{([^}]*)}|([^$]+)|\\$")
private val typeElParser = SpelExpressionParser()

/**
 * 解析格式示例： DECIMAL(${size_precision}, ${scale})
 */
private fun parseTypeDesc(str: String): List<Any> {
    val list = mutableListOf<Any>()

    val matcher = typeStrPattern.matcher(str)
    while (matcher.find()) {
        var group = matcher.group(1)
        if (group != null) {
            // spel expression
            val condition = typeElParser.parseExpression(group)
            list.add(condition)
            continue
        }
        group = matcher.group(2)
        if (group != null) {
            // pure text
            list.add(group)
        }
    }

    return list
}