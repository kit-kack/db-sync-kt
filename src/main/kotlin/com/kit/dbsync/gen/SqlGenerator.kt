// Created by kitkack on 2025/7/5.
package com.kit.dbsync.gen

import com.kit.dbsync.config.LookupKey
import com.kit.dbsync.dialect.Dialect
import com.kit.dbsync.model.Row
import com.kit.dbsync.model.Table
import com.kit.dbsync.model.TableColumn
import org.springframework.util.PropertyPlaceholderHelper
import java.util.Properties
import java.util.StringJoiner

/**
 * sql生成器
 */
class SqlGenerator(
    internal val table: Table,
    internal val schema: String?,
    internal val dialect: Dialect
){


    /**
     * 有参数的sql生成
     */
    fun <P> genSql(sqlType: SqlType<LookupKey<P>>, params: P): SqlResult{
        // 先执行dialect的sql生成方法
        val sql = dialect.genSql(sqlType,params)
        if(sql != null){
            return SqlResult(sqlType,sql)
        }
        return genDmlSql(sqlType,table,params as Any) ?: resolveSql(sqlType,params)
    }

    /**
     * 无参数的sql生成
     */
    fun genSql(sqlType: SqlType<Unit>): SqlResult{
        // 先执行dialect的sql生成方法
        val sql = dialect.genSql(sqlType)
        if(sql != null){
            return SqlResult(sqlType,sql)
        }
        return resolveSql(sqlType,null)
    }
}

// 提供基本的一些sql参数并解析生成sql
private val helper = PropertyPlaceholderHelper($$"${", "}")
private fun SqlGenerator.resolveSql(sqlType: SqlType<*>, params: Any?): SqlResult {
    val properties = Properties()
    properties["tableName"] = if(schema.isNullOrBlank() )  table.tableName else "${schema}.${table.tableName}"
    properties["tableComment"] = table.tableComment ?: ""
    if(params != null && params is TableColumn){
        properties["columnName"] = params.columnName
        properties["columnType"] = params.humanReadableColumnType
        properties["columnComment"] = params.remarks ?: ""
    }
    val sql = requireNotNull(dialect.sqlGenerateTemplates[sqlType]){
        "Dialect实现类中请配置[${sqlType.sqlKey}]模板"
    }
    return SqlResult(sqlType,helper.replacePlaceholders(sql,properties))
}

/**
 * 获取列值
 */
internal fun SqlGenerator.getColumnValue(row: Row,columnName: String): String{
    val value = row[columnName] ?: return "NULL"
    if(value is Number){
        return value.toString()
    }
    // 单引号转义
    return dialect.translateEscapeCharsWhenStorage(value.toString())
}

/**
 * 生成多个column=value,...拼接的字符串
 */
internal fun SqlGenerator.computeColumnJoin(row: Row,columnList: Collection<String>, joiner : String, isOnlyIncludeExist: Boolean = false,ignoredColumnName: Boolean = false): String {
    val sb = StringJoiner(joiner)
    columnList.forEach {
        if(!isOnlyIncludeExist || row.containsKey(it) ){
            this.getColumnValue(row,it).apply {
                sb.add(if(ignoredColumnName) this else "$it = $this")
            }
        }
    }
    return sb.toString()
}