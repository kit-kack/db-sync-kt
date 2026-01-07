package com.kit.dbsync.core.dialect

import cn.hutool.core.date.DateTime
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.support.GenContext
import com.kit.dbsync.core.gen.result.support.GenParams
import com.kit.dbsync.core.model.TableColumnType
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

private const val DATE_FORMAT_PATTERN_FOR_SQL = "YYYY-MM-DD HH24:MI:SS"
private const val DATE_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss"
private const val TIMESTAMP_FORMAT_PATTERN_FOR_SQL = "YYYY-MM-DD HH24:MI:SS"
private const val TIMESTAMP_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss"

class OracleDialect : Dialect {
    /**
     * 处理SQL关键字
     */
    override fun translateIfIsKeyword(mayBeKeywordWord: String) = "\"${mayBeKeywordWord}\""

    /**
     * 保存到本地文件内容时处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(
        value: Any,
        columnType: TableColumnType,
        context: GenContext
    ): String {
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
            return "HEXTORAW(" + value.joinToString("") { "%02X".format(it) } + ")"
        }
        if(value is Date){
            if("date".equals(columnType.name,true)){
                return "TO_DATE('${DateTime.of(value).toString(DATE_FORMAT_PATTERN_FOR_JAVA)}','${DATE_FORMAT_PATTERN_FOR_SQL}')"
            }
            if(columnType.name.contains("timestamp",true)){
                val (timestampFormatForJava,timestampFormatForSql) = genTimestampFormatByScale(columnType.scale)
                return "TO_TIMESTAMP('${DateTimeFormatter.ofPattern(timestampFormatForJava).format(LocalDateTime.ofInstant(value.toInstant(), ZoneId.systemDefault()))}','${timestampFormatForSql}')"
            }
        }

        val valueStr = value.toString()

        val str = valueStr.replace(
            "[\r\n\t']".toRegex()
        ) {
            when (it.value) {
                "\r" -> "' || CHR(13) || '"
                "\n" -> "' || CHR(10) || '"
                "\t" -> "' || CHR(9) || '"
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
                val tableComment = this.translateEscapeCharsWhenStorage(params.getChangedItem(sqlType),TableColumnType.TEXT_TYPE,context)
                "${style("comment on table")} ${context.transformedTableName} ${style("is")} $tableComment;"
            }
            SqlType.MODIFY_COLUMN -> {
                val column = params.getChangedItem(sqlType)
                val columnComment = this.translateEscapeCharsWhenStorage(column.remarks ?: "",TableColumnType.TEXT_TYPE,context)
                """
                    $prefix ${style("modify")} ${transformIfIsKeyword(column.columnName)} ${column.columnType.getSafeHumanReadableType()};
                    ${style("comment on column")} ${context.transformedTableName}.${transformIfIsKeyword(column.columnName)} ${style("is")} $columnComment;
                """.trimIndent()
            }
            SqlType.ADD_COLUMN -> {
                val column = params.getChangedItem(sqlType)
                val columnComment = this.translateEscapeCharsWhenStorage(column.remarks ?: "",TableColumnType.TEXT_TYPE,context)
                """
                    $prefix ${style("add")} ${transformIfIsKeyword(column.columnName)} ${column.columnType.getSafeHumanReadableType()};
                    ${style("comment on column")} ${context.transformedTableName}.${transformIfIsKeyword(column.columnName)} ${style("is")} $columnComment;
                """.trimIndent()
            }
            else -> error("not support sqlType: $sqlType")
        }
    }



    private fun genTimestampFormatByScale(scale: Int): Pair<String,String>{
        if( scale == 0){
            return TIMESTAMP_FORMAT_PATTERN_FOR_JAVA to TIMESTAMP_FORMAT_PATTERN_FOR_SQL
        }
        return (TIMESTAMP_FORMAT_PATTERN_FOR_JAVA + "." + "n".repeat(scale)) to ("$TIMESTAMP_FORMAT_PATTERN_FOR_SQL.FF$scale")
    }
}
