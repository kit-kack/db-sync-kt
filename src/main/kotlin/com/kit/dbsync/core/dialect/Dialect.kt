// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect

import com.kit.dbsync.core.config.LookupKey
import com.kit.dbsync.core.gen.result.SqlType

interface Dialect {
    /**
     * 保存到本地文件内容时处理转义字符
     */
    fun translateEscapeCharsWhenStorage(value: String, columnType: String): String


    /**
     * 有参数的sql生成
     * @param sqlType sql类型
     * @param params 参数
     * 注意：LookupKey类只是用来提供参数类型信息，并无特殊作用
     * @return 如果返回null，则使用默认的sql生成器生成sql
     */
    fun <P> genSql(sqlType: SqlType<LookupKey<P>>, params: P): String? = null

    /**
     * 无参数的sql生成
     */
    fun genSql(sqlType: SqlType<Unit>): String? = null


    /**
     * 优先使用genSql方法，如果返回null则寻找对应模板去生成sql
     */
    val sqlGenerateTemplates: Map<SqlType<*>,String>


    companion object{
        val BASE_SQL_GENERATE_TEMPLATES:  Array<Pair<SqlType<*>,String>> = arrayOf(
            SqlType.DROP_COLUMN to $$"alter table ${tableName} drop column ${columnName};",
            SqlType.TRUNCATE to $$"truncate table ${tableName};"
        )
    }
}