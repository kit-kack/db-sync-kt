// Created by kitkack on 2025/7/5.
package com.kit.dbsync.core.result


import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.support.GenContext
import com.kit.dbsync.core.result.support.GenParams
import com.kit.dbsync.core.utils.None
import com.kit.dbsync.core.utils.Option
import com.kit.dbsync.core.utils.Some

typealias KeywordHandleFunc = (lowerKeywords: String) -> String

/**
 * sql生成器
 * @param style 关键字大小写处理方式
 * @param transformIfIsKeyword 如果是SQL关键字,则添加反引号
 * @param isIncludeSchema 生成SQL中是否包含schema
 */
class SqlGenerator(
    val table: Table,
    val dialectInstance: Dialect,
    val style: KeywordHandleFunc,
    val transformIfIsKeyword: KeywordHandleFunc,
    val isIncludeSchema: Boolean,
    val sqlOutputStyle: SqlOutputStyle,
    val supportBatchInsert: Boolean,
    val batchInsertSize: Int
) {


    val transformedTableName = getTransformedTableName(table.tableName)

    val genContext =
        GenContext(
            table,
            transformedTableName,
            transformIfIsKeyword,
            style,
            sqlOutputStyle
        )

    fun getTransformedTableName(tableName: String): String {
        return if (table.schemaName.isNullOrBlank() || !this.isIncludeSchema) transformIfIsKeyword(tableName) else "${
            transformIfIsKeyword(table.schemaName)
        }.${
            transformIfIsKeyword(tableName)
        }"
    }

    /**
     * 保存到本地文件内容时处理转义字符
     */
    fun translateEscapeCharsWhenStorage(value: Any, columnType: TableColumnType): String {
        return dialectInstance.translateEscapeCharsWhenStorage(value, columnType, this.genContext)
    }

    /**
     * 有参数的sql生成
     */
    fun unsafeGenSql(
        sqlType: SqlType<*>,
        params: Any?,
        callback: com.kit.dbsync.core.result.builder.SqlBuilderCallback?
    ): Option<SqlResult> {
        val sqlBuilderOption = dialectInstance.genSql(
            sqlType, this,
            GenParams(params)
        )

        if (sqlBuilderOption !is Some) {
            // TODO: 拦截错误事件，而不是直接错误
            check(sqlBuilderOption is None) {
                "not support sqlType: ${sqlType.sqlKey}(${sqlType.remark})"
            }
            return sqlBuilderOption
        }
        val sqlBuilder = sqlBuilderOption.get()
        callback?.accept(sqlBuilder)
        return Some(SqlResult(sqlType, sqlBuilder.allBuild()))
    }

}


/**
 * 获取列值
 */
internal fun SqlGenerator.getColumnValue(row: Map<String, Any?>, lowerColumnName: String): String {
    val value = row[lowerColumnName] ?: return this.style("null")
    val columnType = table.lowerColumnTypeLookupMap[lowerColumnName]!!
    // 单引号转义
    return dialectInstance.translateEscapeCharsWhenStorage(value, columnType, this.genContext)
}