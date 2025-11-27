package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.getColumnValue
import com.kit.dbsync.core.model.Row
import java.util.*
import java.util.function.Function

abstract class SqlBuilder(protected val sqlGenerator: SqlGenerator) {
    private val columnOriginSqlContextValueMap = mutableMapOf<String, String>()
    private val columnOriginSqlFuncValueMap = mutableMapOf<String, Function<Row, String>>()


    fun originSql(column: String, originSql: String){
        this.columnOriginSqlContextValueMap[column.lowercase()] = originSql
    }

    fun originSql(column: String, originSql: Function<Row, String>){
        this.columnOriginSqlFuncValueMap[column.lowercase()] = originSql
    }


    abstract fun build(rowList: Collection<Row>): String


    /**
     * 获取所有列名
     */
    fun getAllColumnNames(): MutableSet<String> {
        return sqlGenerator.table.columnList.map {
            it.columnName
        }.toMutableSet()
    }


    /**
     * 获取列值
     */
    fun getColumnValue(row: Row, columnName: String): String{
        val lowerCaseColumnName = columnName.lowercase()
        if(this.columnOriginSqlContextValueMap.containsKey(lowerCaseColumnName)){
            return this.columnOriginSqlContextValueMap[lowerCaseColumnName] ?: "NULL"
        }
        if(this.columnOriginSqlFuncValueMap.containsKey(lowerCaseColumnName)){
            return this.columnOriginSqlFuncValueMap[lowerCaseColumnName]?.apply(row) ?: "NULL"
        }
        return sqlGenerator.getColumnValue(row,columnName)
    }



    /**
     * 生成多个column=value,...拼接的字符串
     */
    fun computeColumnJoin(row: Row,columnList: Collection<String>, joiner : String, isOnlyIncludeExist: Boolean = false,ignoredColumnName: Boolean = false): String {
        val sb = StringJoiner(joiner)
        columnList.forEach {
            if(!isOnlyIncludeExist || row.containsKey(it) ){
                this.getColumnValue(row,it).apply {
                    sb.add(if(ignoredColumnName) this else "${sqlGenerator.transformIfIsKeyword(it)} = $this")
                }
            }
        }
        return sb.toString()
    }
}



typealias SqlBuilderCallback = (SqlBuilder) -> Unit
