// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect

import cn.hutool.core.date.DateTime
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.support.GenContext
import com.kit.dbsync.core.gen.result.support.GenParams
import com.kit.dbsync.core.model.TableColumnType
import java.util.*


@Suppress("unused")
class MySqlDialect : Dialect {
    /**
     * 处理SQL关键字
     */
    override fun translateIfIsKeyword(mayBeKeywordWord: String) = "`${mayBeKeywordWord}`"

    /**
     * 处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(value: Any,columnType: TableColumnType,context: GenContext): String {
        if(value is Number){
            return value.toString()
        }
        if(value is Boolean){
            return if(value){
                "1"
            }else{
                "0"
            }
        }
        if(value is ByteArray){
            return  "0x" + value.joinToString("") { "%02X".format(it) }
        }
        if(value is Date && "year".equals(columnType.name,true)){
            return "'${DateTime.of(value).year()}'"
        }

        val valueStr = value.toString()

        val str = valueStr.replace(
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
                val tableComment = this.translateEscapeCharsWhenStorage(params.getChangedItem(sqlType), TableColumnType.TEXT_TYPE,context)
                "$prefix ${style("comment")} $tableComment;"
            }
            SqlType.MODIFY_COLUMN,SqlType.ADD_COLUMN -> {
                val column = params.getChangedItem(sqlType)
                val columnComment = this.translateEscapeCharsWhenStorage(column.remarks ?: "",TableColumnType.TEXT_TYPE,context)
                "$prefix ${style(if(sqlType == SqlType.MODIFY_COLUMN) "modify" else "add")} ${transformIfIsKeyword(column.columnName)} ${column.columnType.getSafeHumanReadableType()} comment $columnComment;"
            }
            else -> error("not support sqlType: $sqlType")
        }
    }
}
