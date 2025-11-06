// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect

import com.kit.dbsync.core.gen.result.SqlType

@Suppress("unused")
class PostgreSqlDialect : Dialect{
    /**
     * 处理SQL关键字
     */
    override fun translateIfIsKeyword(mayBeKeywordWord: String) = "\"${mayBeKeywordWord}\""

    /**
     * 保存到本地文件内容时处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(value: String,columnType: String): String {
        val isNeedEPrefix = value.contains("[\r\n]".toRegex())
        val str = value.replace(
            "[\r\n'\\\\]".toRegex()
        ) {
            when (it.value) {
                "\r" -> "\\r"
                "\n" -> "\\n"
                "\\" -> if(isNeedEPrefix) "\\\\" else "\\"
                "'" -> "''"
                else -> it.value
            }
        }

        if(isNeedEPrefix){
            return "E'${str}'"
        }
        return "'${str}'"
    }

    /**
     * 优先使用genSql方法，如果返回null则寻找对应模板去生成sql
     */
    override val sqlGenerateTemplates: Map<SqlType<*>, String> = mapOf(
        *Dialect.BASE_SQL_GENERATE_TEMPLATES,
        SqlType.MODIFY_TABLE_COMMENT to
                $$"comment on table ${tableName} is '${tableComment}';",
        SqlType.MODIFY_COLUMN to
                $$"""
                     alter table ${tableName} alter column ${columnName} type ${columnType};
                     comment on column ${tableName}.${columnName} is '${columnComment}';
                """.trimIndent(),
        SqlType.ADD_COLUMN to
                $$"""
                    alter table ${tableName} add column ${columnName} ${columnType};
                    comment on column ${tableName}.${columnName} is '${columnComment}';
                """.trimIndent()
    )
}