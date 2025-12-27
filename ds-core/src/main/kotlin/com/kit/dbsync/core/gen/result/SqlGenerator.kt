// Created by kitkack on 2025/7/5.
package com.kit.dbsync.core.gen.result

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.gen.result.builder.*
import com.kit.dbsync.core.gen.result.support.GenContext
import com.kit.dbsync.core.gen.result.support.GenParams
import com.kit.dbsync.core.model.DatasourceHolder
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.utils.*

typealias KeywordHandleFunc = (lowerKeywords: String) -> String

/**
 * sql生成器
 */
class SqlGenerator(
    internal val table: Table,
    internal val datasourceHolder: DatasourceHolder
){
    private val sqlOutputStyle = datasourceHolder.configFlyweight.sqlOutputStyle
    val style: KeywordHandleFunc = { lowerKeywords ->
        if(this.sqlOutputStyle == SqlOutputStyle.UPPERCASE){
            lowerKeywords.uppercase()
        }else{
            lowerKeywords
        }
    }

    /**
     * 如果是SQL关键字,则添加反引号
     */
    val transformIfIsKeyword : KeywordHandleFunc = { keyword ->
        if(this.datasourceHolder.sqlKeywordSet.contains(keyword.lowercase())){
            this.datasourceHolder.dialectInstance.translateIfIsKeyword(keyword)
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

    val transformedTableName = if(!this.isIncludeSchema) transformIfIsKeyword(table.tableName)  else "${transformIfIsKeyword(datasourceHolder.schema!!)}.${transformIfIsKeyword(table.tableName)}"

    val genContext = GenContext(datasourceHolder.configFlyweight, table,transformedTableName,transformIfIsKeyword,style)

    /**
     * 有参数的sql生成
     */
    internal fun unsafeGenSql(sqlType: SqlType<*>, params: Any?,callback: SqlBuilderCallback?): Option<SqlResult>{
        if(sqlType.statementType == StatementType.DML){
            return genDmlSql(sqlType,params,callback)
        }
        val genParam = GenParams(params)
        return Some(SqlResult(sqlType,datasourceHolder.dialectInstance.genDdlSql(sqlType,genContext,genParam)))
    }


    /**
     * 如果可以生成dml语句，返回生成的sql语句，否则返回null
     */
    @Suppress("unchecked_cast")
    internal fun genDmlSql(sqlType: SqlType<*>,params: Any?,callback: SqlBuilderCallback?): Option<SqlResult> {
        if(sqlType === SqlType.TRUNCATE){
            val sqlBuilder = TruncateSqlBuilder(this)
            callback?.invoke(sqlBuilder)
            return Some(SqlResult(sqlType, sqlBuilder.allBuild()))
        }
        if(params !is Collection<*>){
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
    return datasourceHolder.dialectInstance.translateEscapeCharsWhenStorage(value.toString(),columnType,this.genContext)
}


/**
 * 获取sql生成器
 */
internal fun ConfigFlyweight.getSqlGenerator(tableName: String): SqlGenerator{
    // 这里使用TEST环境的SQL语法生成
    return SqlGenerator(this.sqlTemplate.viewDevTable(tableName),this.testDatasourceHolder)
}

