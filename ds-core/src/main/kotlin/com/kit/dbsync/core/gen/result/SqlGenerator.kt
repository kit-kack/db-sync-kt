// Created by kitkack on 2025/7/5.
package com.kit.dbsync.core.gen.result

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.gen.result.builder.SqlBuilderCallback
import com.kit.dbsync.core.gen.result.support.GenContext
import com.kit.dbsync.core.gen.result.support.GenParams
import com.kit.dbsync.core.model.DatasourceHolder
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.utils.None
import com.kit.dbsync.core.utils.Option
import com.kit.dbsync.core.utils.Some
import com.kit.dbsync.core.utils.asTrue

typealias KeywordHandleFunc = (lowerKeywords: String) -> String

/**
 * sql生成器
 */
class SqlGenerator(
    internal val table: Table,
    internal val datasourceHolder: DatasourceHolder
) {
    private val sqlOutputStyle = datasourceHolder.configFlyweight.sqlOutputStyle
    val style: KeywordHandleFunc = if (this.sqlOutputStyle == SqlOutputStyle.UPPERCASE) {
        { lowerKeywords -> lowerKeywords.uppercase() }
    } else {
        { lowerKeywords -> lowerKeywords }
    }

    /**
     * 如果是SQL关键字,则添加反引号
     */
    val transformIfIsKeyword: KeywordHandleFunc = { keyword ->
        if (this.datasourceHolder.sqlKeywordSet.contains(keyword.lowercase())) {
            val quote = datasourceHolder.dialectInstance.keywordQuote
            quote.first + keyword + quote.second
        } else {
            keyword
        }
    }

    /**
     * 生成SQL中是否包含schema
     */
    val isIncludeSchema =
        datasourceHolder.configFlyweight.genConfig["include-schema"].asTrue()
                && !datasourceHolder.schema.isNullOrBlank()

    val transformedTableName =
        if (!this.isIncludeSchema) transformIfIsKeyword(table.tableName) else "${transformIfIsKeyword(datasourceHolder.schema!!)}.${
            transformIfIsKeyword(table.tableName)
        }"

    val genContext =
        GenContext(datasourceHolder.configFlyweight, table, transformedTableName, transformIfIsKeyword, style)

    /**
     * 保存到本地文件内容时处理转义字符
     */
    fun translateEscapeCharsWhenStorage(value: Any, columnType: TableColumnType): String {
        return datasourceHolder.dialectInstance.translateEscapeCharsWhenStorage(value, columnType, this.genContext)
    }

    /**
     * 有参数的sql生成
     */
    internal fun unsafeGenSql(sqlType: SqlType<*>, params: Any?, callback: SqlBuilderCallback?): Option<SqlResult> {
        val sqlBuilderOption = datasourceHolder.dialectInstance.genSql(sqlType, this, GenParams(params))

        if (sqlBuilderOption !is Some) {
            // TODO: 拦截错误事件，而不是直接错误
            check(sqlBuilderOption is None) {
                "not support sqlType: ${sqlType.remark}"
            }
            return sqlBuilderOption
        }
        val sqlBuilder = sqlBuilderOption.get()
        callback?.invoke(sqlBuilder)
        return Some(SqlResult(sqlType, sqlBuilder.allBuild()))
    }

}


/**
 * 获取列值
 */
internal fun SqlGenerator.getColumnValue(row: Map<String, Any?>, lowerColumnName: String): String {
    val value = row[lowerColumnName] ?: return "NULL"
    val columnType = table.lowerColumnTypeLookupMap[lowerColumnName]!!
    // 单引号转义
    return datasourceHolder.dialectInstance.translateEscapeCharsWhenStorage(value, columnType, this.genContext)
}


/**
 * 获取sql生成器
 */
internal fun ConfigFlyweight.getSqlGenerator(tableName: String): SqlGenerator {
    // 这里使用TEST环境的SQL语法生成
    return SqlGenerator(this.sqlTemplate.viewDevTable(tableName), this.datasourceHolder.test)
}