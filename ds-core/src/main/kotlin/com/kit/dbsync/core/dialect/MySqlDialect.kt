// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect

import com.kit.dbsync.core.gen.result.SqlType

private val MAYBE_BOOL_TYPE_PREFIX = listOf("numeric", "decimal","bit")

@Suppress("unused")
class MySqlDialect : Dialect {
    /**
     * 处理SQL关键字
     */
    override fun translateIfIsKeyword(mayBeKeywordWord: String) = "`${mayBeKeywordWord}`"

    /**
     * 处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(value: String,columnType: String): String {
        if(MAYBE_BOOL_TYPE_PREFIX.any { columnType.startsWith(it) }){
            // 判断是否为true或 false
            if(value === "true"){
                return "1"
            }else if(value === "false"){
                return "0"
            }
        }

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