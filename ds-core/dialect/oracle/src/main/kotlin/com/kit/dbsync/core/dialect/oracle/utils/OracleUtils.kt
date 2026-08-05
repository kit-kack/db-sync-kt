package com.kit.dbsync.core.dialect.oracle.utils

import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlContentType
import com.kit.dbsync.core.result.SqlGenerator

private val ORACLE_STR_REGEX = Regex("""^'(?:[^']|'')*'$""")
private val ORACLE_IDENTIFIER_REGEX = Regex("""^([a-zA-Z0-9_$#.()]*|"(?:[^"]|"")*")$""")

object OracleUtils {

    /**
     * 解析SQL内容类型
     */
    fun resolveSqlContentType(content: String): SqlContentType {
        if (ORACLE_STR_REGEX.matches(content)) {
            return SqlContentType.STRING
        }
        if (ORACLE_IDENTIFIER_REGEX.matches(content)) {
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


fun main() {
    print(ORACLE_IDENTIFIER_REGEX.matches("\"(0dfd)\""))
    print(ORACLE_IDENTIFIER_REGEX.matches("UPPER(\"EMAIL\")"))
}