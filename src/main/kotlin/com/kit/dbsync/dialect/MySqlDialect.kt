// Created by kitkack on 2025/7/13.
package com.kit.dbsync.dialect

import com.kit.dbsync.gen.SqlType

@Suppress("unused")
class MySqlDialect : Dialect {
    /**
     * 处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(value: String): String {
        val str = value.replace(
            "[\r\n'\\\\]".toRegex()
        ) {
            when (it.value) {
                "\r" -> "\\r"
                "\n" -> "\\n"
                "\\" -> "\\\\"
                "'" -> "''"
                else -> it.value
            }
        }
        return "'${str}'"
    }

    /**
     * 优先使用genSql方法，如果返回null则寻找对应模板去生成sql
     */
    override val sqlGenerateTemplates: Map<SqlType<*>, String> = mapOf(
        *Dialect.BASE_SQL_GENERATE_TEMPLATES,
        SqlType.MODIFY_TABLE_COMMENT to
                $$"alter table ${tableName} comment '${tableComment}';",
        SqlType.MODIFY_COLUMN to
                $$"alter table ${tableName} modify ${columnName} ${columnType} comment '${columnComment}';",
        SqlType.ADD_COLUMN to
                $$"alter table ${tableName} add ${columnName} ${columnType} comment '${columnComment}';"
    )
}