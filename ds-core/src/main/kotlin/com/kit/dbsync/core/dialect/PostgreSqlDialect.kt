// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect

import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.support.GenContext
import com.kit.dbsync.core.gen.result.support.GenParams
import com.kit.dbsync.core.model.TableColumnType

@Suppress("unused")
open class PostgreSqlDialect : Dialect{
    /**
     * 处理SQL关键字
     */
    override fun translateIfIsKeyword(mayBeKeywordWord: String) = "\"${mayBeKeywordWord}\""

    /**
     * 保存到本地文件内容时处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(value: Any,columnType: TableColumnType,context: GenContext): String {
        if(value is Number){
            return value.toString()
        }
        if(value is Boolean){
            return if(value) "true" else "false"
        }
        if(value is ByteArray){
            return "'\\x${value.joinToString("") { "%02X".format(it) }}'"
        }

        val valueStr = value.toString()
        val isNeedEPrefix = valueStr.contains("[\r\n]".toRegex())
        val str = valueStr.replace(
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
            return "${context.style("e")}'${str}'"
        }
        return "'${str}'"
    }

    /**
     * 生成ddl语句
     * @param sqlType sql类型
     * @param params 参数
     */
    override fun genDdlSql(
        sqlType: SqlType<*>,
        context: GenContext,
        params: GenParams
    ): String {

        val style = context.style
        val transformIfIsKeyword = context.transformIfIsKeyword
        val prefix = "${style("alter table")} ${context.transformedTableName}"
        return when(sqlType){
            SqlType.DROP_COLUMN -> "$prefix ${style("drop column")} ${transformIfIsKeyword(params.getChangedItem(sqlType).columnName)};"
            SqlType.MODIFY_TABLE_COMMENT -> {
                val tableComment = this.translateEscapeCharsWhenStorage(params.getChangedItem(sqlType),TableColumnType.TEXT_TYPE,context)
                "${style("comment on table")} ${context.transformedTableName} ${style("is")} $tableComment;"
            }
            SqlType.MODIFY_COLUMN -> {
                val column = params.getChangedItem(sqlType)
                val columnComment = this.translateEscapeCharsWhenStorage(column.remarks ?: "",TableColumnType.TEXT_TYPE,context)
                """
                    $prefix ${style("alter column")} ${transformIfIsKeyword(column.columnName)} type ${column.columnType.getSafeHumanReadableType()};
                    ${style("comment on column")} ${context.transformedTableName}.${transformIfIsKeyword(column.columnName)} ${style("is")} $columnComment;
                """.trimIndent()
            }
            SqlType.ADD_COLUMN -> {
                val column = params.getChangedItem(sqlType)
                val columnComment = this.translateEscapeCharsWhenStorage(column.remarks ?: "",TableColumnType.TEXT_TYPE,context)
                """
                    $prefix ${style("add column")} ${transformIfIsKeyword(column.columnName)} ${column.columnType.getSafeHumanReadableType()};
                    ${style("comment on column")} ${context.transformedTableName}.${transformIfIsKeyword(column.columnName)} ${style("is")} $columnComment;
                """.trimIndent()
            }
            else -> error("not support sqlType: $sqlType")
        }
    }
}
