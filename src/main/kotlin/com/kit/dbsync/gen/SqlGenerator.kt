// Created by kitkack on 2025/7/5.
package com.kit.dbsync.gen

import com.kit.dbsync.config.ConfigFlyweight
import com.kit.dbsync.config.DatasourceHolder
import com.kit.dbsync.config.Env
import com.kit.dbsync.config.LookupKey
import com.kit.dbsync.dialect.Dialect
import com.kit.dbsync.model.Row
import com.kit.dbsync.model.Table
import com.kit.dbsync.model.TableColumn
import com.kit.dbsync.utils.asBoolean
import org.springframework.util.PropertyPlaceholderHelper
import java.util.Properties
import java.util.StringJoiner

/**
 * sql生成器
 */
class SqlGenerator(
    internal val table: Table,
    internal val datasourceHolder: DatasourceHolder
){

    /**
     * 如果是SQL关键字,则添加反引号
     */
    fun transformIfIsKeyword(keyword: String): String{
        return if(this.datasourceHolder.sqlKeywordSet.contains(keyword.lowercase())){
            "`$keyword`"
        } else {
            keyword
        }
    }
    val transformedTableName = transformIfIsKeyword(table.tableName)
    /**
     * 生成SQL中是否包含schema
     */
    val isIncludeSchema =
        datasourceHolder.configFlyweight.genConfig["includeSchema"].asBoolean() == true
            && !datasourceHolder.schema.isNullOrBlank()

    /**
     * 有参数的sql生成
     */
    fun <P> genSql(sqlType: SqlType<LookupKey<P>>, params: P): SqlResult{
        // 先执行dialect的sql生成方法
        val sql = datasourceHolder.dialectInstance.genSql(sqlType,params)
        if(sql != null){
            return SqlResult(sqlType,sql)
        }
        return genDmlSql(sqlType,params as Any) ?: resolveSql(sqlType,params)
    }

    /**
     * 无参数的sql生成
     */
    fun genSql(sqlType: SqlType<Unit>): SqlResult{
        // 先执行dialect的sql生成方法
        val sql = datasourceHolder.dialectInstance.genSql(sqlType)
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
    properties["tableName"] = if(!this.isIncludeSchema) transformedTableName  else "${transformIfIsKeyword(datasourceHolder.schema!!)}.${transformedTableName}"
    properties["tableComment"] = table.tableComment ?: ""
    if(params != null && params is TableColumn){
        properties["columnName"] = transformIfIsKeyword(params.columnName)
        properties["columnType"] = params.humanReadableColumnType
        properties["columnComment"] = params.remarks ?: ""
    }
    val sql = requireNotNull(datasourceHolder.dialectInstance.sqlGenerateTemplates[sqlType]){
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
    val columnType = row._tableRef.columnTypeLookupMap[columnName]!!
    // 单引号转义
    return datasourceHolder.dialectInstance.translateEscapeCharsWhenStorage(value.toString(),columnType)
}

/**
 * 生成多个column=value,...拼接的字符串
 */
internal fun SqlGenerator.computeColumnJoin(row: Row,columnList: Collection<String>, joiner : String, isOnlyIncludeExist: Boolean = false,ignoredColumnName: Boolean = false): String {
    val sb = StringJoiner(joiner)
    columnList.forEach {
        if(!isOnlyIncludeExist || row.containsKey(it) ){
            this.getColumnValue(row,it).apply {
                sb.add(if(ignoredColumnName) this else "${this@computeColumnJoin.transformIfIsKeyword(it)} = $this")
            }
        }
    }
    return sb.toString()
}

/**
 * 获取sql生成器
 */
fun ConfigFlyweight.getSqlGenerator(table: Table): SqlGenerator{
    // 这里使用TEST环境的SQL语法生成
    return SqlGenerator(table,this.testDatasourceHolder)
}
