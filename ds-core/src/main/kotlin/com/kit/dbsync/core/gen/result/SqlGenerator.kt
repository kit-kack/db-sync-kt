// Created by kitkack on 2025/7/5.
package com.kit.dbsync.core.gen.result

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.gen.result.builder.DeleteSqlBuilder
import com.kit.dbsync.core.gen.result.builder.InsertSqlBuilder
import com.kit.dbsync.core.gen.result.builder.SqlBuilderCallback
import com.kit.dbsync.core.gen.result.builder.UpdateSqlBuilder
import com.kit.dbsync.core.model.DatasourceHolder
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.utils.*
import org.springframework.util.PropertyPlaceholderHelper
import java.util.*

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
            this.datasourceHolder.dialectInstance.translateIfIsKeyword(keyword)
        } else {
            keyword
        }
    }
    val transformedTableName = transformIfIsKeyword(table.tableName)
    /**
     * 生成SQL中是否包含schema
     */
    val isIncludeSchema =
        datasourceHolder.configFlyweight.genConfig["includeSchema"].asTrue()
            && !datasourceHolder.schema.isNullOrBlank()

    /**
     * 有参数的sql生成
     */
    internal fun unsafeGenSql(sqlType: SqlType<*>, params: Any?,callback: SqlBuilderCallback?): Option<SqlResult>{
        val sql = datasourceHolder.dialectInstance.genSql(sqlType,params)
        if(sql != null){
            return Some(SqlResult(sqlType,sql))
        }
        return genDmlSql(sqlType,params,callback).computedIfNone {
            resolveSql(sqlType,params)
        }
    }


    /**
     * 如果可以生成dml语句，返回生成的sql语句，否则返回null
     */
    @Suppress("unchecked_cast")
    internal fun genDmlSql(sqlType: SqlType<*>,params: Any?,callback: SqlBuilderCallback?): Option<SqlResult> {
        if(sqlType.statementType != StatementType.DML || params !is Collection<*>){
            return None
        }
        val tableRowList = params as Collection<TableRow>
        if(tableRowList.isEmpty()){
            return Empty
        }

        val sqlBuilder =  when(sqlType){
            SqlType.BATCH_INSERT,SqlType.BATCH_INSERT_WITHOUT_DELETE  -> InsertSqlBuilder(this,tableRowList).also {
                if(sqlType == SqlType.BATCH_INSERT){
                    it.prefixBuilder = DeleteSqlBuilder(this,table.lowerLogicPrimaryKeys,tableRowList)
                }
            }
            SqlType.BATCH_DELETE -> DeleteSqlBuilder(this,table.lowerLogicPrimaryKeys,tableRowList)
            SqlType.BATCH_DELETE_GROUP -> DeleteSqlBuilder(this,tableRowList.first().keys,tableRowList)
            SqlType.BATCH_UPDATE_ALL -> UpdateSqlBuilder(this,false,tableRowList)
            SqlType.BATCH_UPDATE_DIFF -> UpdateSqlBuilder(this,true,tableRowList)
            else -> return None
        }
        callback?.invoke(sqlBuilder)
        return Some(SqlResult(sqlType,sqlBuilder.allBuild()))
    }
}

// 提供基本的一些sql参数并解析生成sql
private val helper = PropertyPlaceholderHelper($$"${", "}")
private fun SqlGenerator.resolveSql(sqlType: SqlType<*>, params: Any?): Option<SqlResult> {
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
    return Some(SqlResult(sqlType,helper.replacePlaceholders(sql,properties)))
}

/**
 * 获取列值
 */
internal fun SqlGenerator.getColumnValue(row: Map<String,Any?>,lowerColumnName: String): String{
    val value = row[lowerColumnName] ?: return "NULL"
    if(value is Number){
        return value.toString()
    }
    val columnType = table.lowerColumnTypeLookupMap[lowerColumnName]!!
    // 单引号转义
    return datasourceHolder.dialectInstance.translateEscapeCharsWhenStorage(value.toString(),columnType)
}


/**
 * 获取sql生成器
 */
internal fun ConfigFlyweight.getSqlGenerator(tableName: String): SqlGenerator{
    // 这里使用TEST环境的SQL语法生成
    return SqlGenerator(this.sqlTemplate.viewDevTable(tableName),this.testDatasourceHolder)
}

/**
 * 获取sql生成器
 */
internal fun ConfigFlyweight.getSqlGenerator(table: Table): SqlGenerator{
    // 这里使用TEST环境的SQL语法生成
    return SqlGenerator(table,this.testDatasourceHolder)
}
