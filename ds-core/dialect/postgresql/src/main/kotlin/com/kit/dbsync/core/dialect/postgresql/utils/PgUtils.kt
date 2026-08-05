// Created by kitkack on 2026/6/19.
package com.kit.dbsync.core.dialect.postgresql.utils

import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlContentType
import com.kit.dbsync.core.result.SqlGenerator


private val PG_STR_REGEX = Regex("^(?:'(?:[^']|'')*'|[Ee]'(?:[^'\\\\]|\\\\.)*')$")
private val PG_IDENTIFIER_REGEX = Regex("""^([a-zA-Z0-9_.()]*|"(?:[^"]|"")*")$""")


object PgUtils {


    /**
     * 是否为需要标注NOT NULL的类型
     */
    fun isNeedNotNullMarkedType(column: TableColumn): Boolean {
        if (!column.nonNull) {
            return false
        }
        // 判断是否为强制NOT NULL的类型，此时生成的SQL中无需标注NOT NULL
        val dataType = column.columnType.getSafeLowerHumanReadableType()
        if (dataType.contains("serial")) {
            return false
        }
        return true
    }

    /**
     * 解析SQL内容类型
     */
    fun resolveSqlContentType(content: String): SqlContentType {
        if (PG_STR_REGEX.matches(content)) {
            return SqlContentType.STRING
        }
        if (PG_IDENTIFIER_REGEX.matches(content)) {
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
        val sqlContentType = this.resolveSqlContentType(content)
        return when (sqlContentType) {
            SqlContentType.IDENTIFIER -> sqlGenerator.style(content)
            SqlContentType.STRING -> content
            SqlContentType.EXPR -> "($content)"
        }
    }
}