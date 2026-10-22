// Created by kitkack on 2026/6/24.
package com.kit.dbsync.core.dialect.mysql.utils

import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlContentType
import com.kit.dbsync.core.result.SqlGenerator


private val MYSQL_STR_REGEX = Regex("""^'(?:[^'\\]|\\.|'')*'$""")
private val MYSQL_IDENTIFIER_REGEX = Regex("""^([a-zA-Z0-9_$.()]*|`(?:[^`]|``)*`)$""")

/**
 * 日期时间类型：information_schema 中这些类型的默认值是不带引号的字面量
 */
private val MYSQL_TEMPORAL_TYPES = setOf("date", "time", "datetime", "timestamp", "year")

/**
 * 日期时间字面量，例如 0000-00-00、0000-00-00 00:00:00、00:00:00
 */
private val MYSQL_TEMPORAL_LITERAL_REGEX = Regex(
    """^\d{4}-\d{1,2}-\d{1,2}([ T]\d{1,2}:\d{1,2}:\d{1,2}(\.\d{1,6})?)?$|^\d{1,2}:\d{1,2}:\d{1,2}(\.\d{1,6})?$"""
)

object MySqlUtils {


    /**
     * 解析SQL内容类型
     */
    fun resolveSqlContentType(content: String): SqlContentType {
        if (MYSQL_STR_REGEX.matches(content)) {
            return SqlContentType.STRING
        }
        if (MYSQL_IDENTIFIER_REGEX.matches(content)) {
            return SqlContentType.IDENTIFIER
        }
        return SqlContentType.EXPR
    }

    /**
     * 如果需要则添加括号
     */
    fun addBracketIfNeed(content: String, columnType: TableColumnType, sqlGenerator: SqlGenerator): String {
        // 字符串类型
        if (columnType.charOctetLength > 0) {
            return sqlGenerator.translateEscapeCharsWhenStorage(content, TableColumnType.TEXT_TYPE)
        }
        // 日期时间类型的字面量默认值必须加引号，否则会生成 default (0000-00-00 00:00:00) 这类非法语法
        if (this.isTemporalLiteral(content, columnType)) {
            return sqlGenerator.translateEscapeCharsWhenStorage(content, TableColumnType.TEXT_TYPE)
        }
        val sqlContentType = this.resolveSqlContentType(content)
        return when (sqlContentType) {
            SqlContentType.IDENTIFIER -> sqlGenerator.style(content)
            SqlContentType.STRING -> content
            SqlContentType.EXPR -> "($content)"
        }
    }

    /**
     * 是否为日期时间类型的字面量默认值（如 0000-00-00 00:00:00）
     */
    private fun isTemporalLiteral(content: String, columnType: TableColumnType): Boolean {
        if (!MYSQL_TEMPORAL_TYPES.contains(columnType.name.lowercase())) {
            return false
        }
        return MYSQL_TEMPORAL_LITERAL_REGEX.matches(content.trim())
    }
}
