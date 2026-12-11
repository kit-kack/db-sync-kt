package com.kit.dbsync.core.dialect.oracle.cmd

import com.kit.dbsync.core.query.SqlQuery

/**
 * Oracle 字典不直接给出对象的完整定义，这里读取 USER_SOURCE 并按行号拼接源码。
 * 每行 TEXT 是否带换行符随驱动/版本而异，缺换行时补一个，保证多行源码不会被拼在同一行。
 * @param sourceType USER_SOURCE.TYPE，如 PROCEDURE / TRIGGER
 * @return key = 对象名（USER_SOURCE.NAME），value = 源码全文
 */
internal fun SqlQuery.queryUserSource(sourceType: String): Map<String, String> {
    val rows = this.query(
        """
        SELECT s.NAME AS object_name, s.LINE AS line, s.TEXT AS text
        FROM USER_SOURCE s
        WHERE s.TYPE = '$sourceType'
        ORDER BY s.NAME, s.LINE
        """.trimIndent()
    )
    return rows.groupBy { it["object_name"].toString() }.mapValues { (_, lines) ->
        buildString {
            lines.forEach { line ->
                val text = line["text"]?.toString().orEmpty()
                append(text)
                if (!text.endsWith('\n')) {
                    append('\n')
                }
            }
        }.trim()
    }
}
