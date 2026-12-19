package com.kit.dbsync.core.model

/**
 * 字段默认值的跨方言比较键归一化。
 *
 * 各数据库元数据对默认值的文本表示不同：
 * - Oracle（USER_TAB_COLS.DATA_DEFAULT）、PostgreSQL / Kingbase（column_default）返回 SQL 表达式原文，
 *   字符串字面量带单引号（如 `'A'`）；PostgreSQL 的显式类型转换在读取时已由 PgExplicitTypeRemover 去除。
 * - MySQL（information_schema.columns.COLUMN_DEFAULT）返回字面量内容本身，字符串不带引号（如 `A`）。
 *
 * 比较键分为两类：
 * - `literal:` 前缀：字面量内容（SQL 字符串字面量已去引号并还原 `''` 转义；MySQL 的裸值直接作为内容）
 * - `expression:` 前缀：表达式原文（如 CURRENT_TIMESTAMP、nextval(...)），保留原语义
 *
 * 因此 `'A'` 与 `A` 归一化为同一键，而字符串 `'CURRENT_TIMESTAMP'` 与表达式 `CURRENT_TIMESTAMP` 不会混同。
 */
object DefaultValueNormalizer {

    private const val LITERAL_PREFIX = "literal:"
    private const val EXPRESSION_PREFIX = "expression:"

    /** SQL 单引号字符串字面量（支持 N'...' 形式，内部单引号用 '' 转义） */
    private val SQL_STRING_LITERAL_REGEX = Regex("""^(?:[nN])?'((?:[^']|'')*)'$""")

    /** 数字字面量（Oracle / PostgreSQL 元数据中不带引号） */
    private val NUMBER_LITERAL_REGEX = Regex("""^[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][+-]?\d+)?$""")

    /** MySQL 时间类型默认值中可能出现的函数表达式（部分 MySQL 版本的 EXTRA 不含 DEFAULT_GENERATED） */
    private val MYSQL_TEMPORAL_FUNCTION_REGEX = Regex(
        """(?i)^(?:current_timestamp|current_date|current_time|localtime|localtimestamp|utc_timestamp|utc_date|utc_time|now|curdate|curtime|sysdate)(?:\(\s*\d*\s*\))?$"""
    )

    /**
     * 按 SQL 表达式语义归一化（Oracle / PostgreSQL / Kingbase 的元数据形态）。
     * 返回 null 表示无默认值（NULL）。
     */
    fun sqlExpressionDefaultKey(raw: String?): String? {
        val value = raw?.trim() ?: return null
        if (value.isEmpty() || value.equals("null", ignoreCase = true)) return null
        val literalMatch = SQL_STRING_LITERAL_REGEX.matchEntire(value)
        if (literalMatch != null) {
            return literalKey(literalMatch.groupValues[1].replace("''", "'"))
        }
        if (NUMBER_LITERAL_REGEX.matches(value)) {
            return literalKey(value)
        }
        if (value.equals("true", ignoreCase = true) || value.equals("false", ignoreCase = true)) {
            return literalKey(value.lowercase())
        }
        return expressionKey(value)
    }

    /**
     * 归一化 MySQL information_schema.columns.COLUMN_DEFAULT 的默认值。
     * @param isExpressionDefault 该默认值是否为表达式（EXTRA 含 DEFAULT_GENERATED，或时间类型函数默认值）
     */
    fun mysqlDefaultKey(raw: String?, isExpressionDefault: Boolean): String? {
        val value = raw ?: return null
        if (isExpressionDefault) {
            return expressionKey(value.trim())
        }
        return literalKey(value)
    }

    /**
     * MySQL 时间类型默认值是否为 CURRENT_TIMESTAMP 等函数表达式
     * （部分 MySQL 版本对这类默认值的 EXTRA 不含 DEFAULT_GENERATED，需要按原文识别）
     */
    fun isMysqlTemporalFunctionDefault(raw: String?): Boolean {
        val value = raw?.trim() ?: return false
        return MYSQL_TEMPORAL_FUNCTION_REGEX.matches(value)
    }

    private fun literalKey(content: String): String = LITERAL_PREFIX + content

    private fun expressionKey(expression: String): String = EXPRESSION_PREFIX + expression
}
