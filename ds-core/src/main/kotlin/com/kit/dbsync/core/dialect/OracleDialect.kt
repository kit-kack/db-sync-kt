package com.kit.dbsync.core.dialect

import cn.hutool.core.date.DateTime
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.support.GenContext
import com.kit.dbsync.core.gen.result.support.GenParams
import com.kit.dbsync.core.model.TableColumnType
import java.util.*

private const val DATE_FORMAT_PATTERN_FOR_SQL = "YYYY-MM-DD HH24:MI:SS"
private const val DATE_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss"
private const val TIMESTAMP_FORMAT_PATTERN_FOR_SQL = "YYYY-MM-DD HH24:MI:SS.FF3"
private const val TIMESTAMP_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss.SSS"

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
                return "TO_TIMESTAMP('${DateTime.of(value).toString(TIMESTAMP_FORMAT_PATTERN_FOR_JAVA)}','${TIMESTAMP_FORMAT_PATTERN_FOR_SQL}')"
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
        TODO("Not yet implemented")
    }
}
