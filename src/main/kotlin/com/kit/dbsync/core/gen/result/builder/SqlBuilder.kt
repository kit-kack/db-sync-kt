package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.getColumnValue
import com.kit.dbsync.core.model.Row
import java.util.*
import java.util.function.Function

abstract class SqlBuilder(protected val sqlGenerator: SqlGenerator) {
    protected val assignColumnOriginSqlContextValueMap = mutableMapOf<String, String>()
    protected val assignColumnOriginSqlFuncValueMap = mutableMapOf<String, Function<Row, String>>()
    protected val valueColumnOriginSqlContextValueMap = mutableMapOf<String, String>()
    protected val valueColumnOriginSqlFuncValueMap = mutableMapOf<String, Function<Row, String>>()


    fun originSql(pos: Position, column: String, originSql: String){
        when(pos){
            Position.ASSIGN -> this.assignColumnOriginSqlContextValueMap[column.lowercase()] = originSql
            Position.VALUE -> this.valueColumnOriginSqlContextValueMap[column.lowercase()] = originSql
        }
    }

    fun originSql(pos: Position, column: String, originSql: Function<Row, String>){
        when(pos){
            Position.ASSIGN -> this.assignColumnOriginSqlFuncValueMap[column.lowercase()] = originSql
            Position.VALUE -> this.valueColumnOriginSqlFuncValueMap[column.lowercase()] = originSql
        }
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
    fun getColumnValue(row: Row,pos: Position, columnName: String): String{
        val lowerCaseColumnName = columnName.lowercase()
        val columnOriginSqlContextValueMap = when(pos){
            Position.ASSIGN -> this.assignColumnOriginSqlContextValueMap
            Position.VALUE -> this.valueColumnOriginSqlContextValueMap
        }
        if(columnOriginSqlContextValueMap.containsKey(lowerCaseColumnName)){
            return columnOriginSqlContextValueMap[lowerCaseColumnName] ?: "NULL"
        }
        val columnOriginSqlFuncValueMap = when(pos){
            Position.ASSIGN -> this.assignColumnOriginSqlFuncValueMap
            Position.VALUE -> this.valueColumnOriginSqlFuncValueMap
        }
        if(columnOriginSqlFuncValueMap.containsKey(lowerCaseColumnName)){
            return columnOriginSqlFuncValueMap[lowerCaseColumnName]?.apply(row) ?: "NULL"
        }
        return sqlGenerator.getColumnValue(row,columnName)
    }



    /**
     * 生成多个column=value,...拼接的字符串
     */
    fun computeColumnJoin(row: Row,columnList: Collection<String>, joiner : String, pos: Position,isOnlyIncludeExist: Boolean = false ): String {
        val sb = StringJoiner(joiner)
        columnList.forEach {
            if(!isOnlyIncludeExist || row.containsKey(it) ){
                this.getColumnValue(row,pos,it).apply {
                    sb.add(if(pos == Position.VALUE) this else "${sqlGenerator.transformIfIsKeyword(it)} = $this")
                }
            }
        }
        return sb.toString()
    }
}



typealias SqlBuilderCallback = (SqlBuilder) -> Unit

enum class Position {
    VALUE,
    ASSIGN
}
