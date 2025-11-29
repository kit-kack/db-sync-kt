package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.able.OriginSql
import com.kit.dbsync.core.gen.result.getColumnValue
import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.RowImpl
import com.kit.dbsync.core.model.TableRow
import java.util.*
import java.util.function.Function




typealias SqlBuilderCallback = (SqlBuilder) -> Unit

enum class Position {
    VALUE,
    SET_ASSIGN,
    WHERE_ASSIGN
}




internal typealias MappingToPosRow = (TableRow, Position) -> Row



abstract class SqlBuilder(val sqlGenerator: SqlGenerator) {
    protected val columnOriginValueMap = mutableMapOf<String, MutableMap<Position, String>>()
    protected val columnOriginFuncMap = mutableMapOf<String, MutableMap<Position,Function<TableRow, String>>>()
    var prefixBuilder: SqlBuilder? = null
    var suffixBuilder: SqlBuilder? = null
    var delegatedBuilder: SqlBuilder? = null
    var mapToPosRow: MappingToPosRow? = null


    fun originSql(pos: Position, column: String, originSql: String){
        this.columnOriginValueMap.computeIfAbsent(column.lowercase()){
            mutableMapOf()
        }[pos] = originSql
    }

    fun originSql(pos: Position, column: String, originSql: Function<TableRow, String>){
        this.columnOriginFuncMap.computeIfAbsent(column.lowercase()){
            mutableMapOf()
        }[pos] = originSql
    }



    internal fun allBuild(): String{
        val prefixSql = this.prefixBuilder?.allBuild()
        val sql = if(this.delegatedBuilder != null) this.delegatedBuilder!!.allBuild() else this.build()
        val suffixSql = this.suffixBuilder?.allBuild()
        return listOfNotNull(prefixSql,sql,suffixSql).joinToString("\n")
    }


    internal abstract fun build(): String


    /**
     * 获取所有列名
     */
    fun getAllColumnNames(): MutableSet<String> {
        return sqlGenerator.table.columnList.map {
            it.columnName
        }.toMutableSet()
    }


    fun mapToPosRowList(tableRowList: Collection<TableRow>, pos: Position, baseKeys: Collection<String>, allowNonExistedKeyAssign: Boolean = true): List<Row>{
        val posRowList = mutableListOf<Row>()
        val keys = this.getExtraKeys(pos)
        tableRowList.forEach { row ->
            posRowList.add(this.computedPosRow(row,pos,baseKeys,allowNonExistedKeyAssign,keys))
        }
        return posRowList
    }

    /**
     * tableRow转换为posRow
     */
    protected fun computedPosRow(tableRow: TableRow, pos: Position,baseKeys: Collection<String>,allowNonExistedKeyAssign: Boolean,extraKeys: Collection<String>): Row {
        val posRow = RowImpl()
        val targetRow = if(this.mapToPosRow != null){
            this.mapToPosRow!!.invoke(tableRow,pos)
        }else{
            tableRow
        }
        // 塞值
        baseKeys.forEach { key ->
            if(allowNonExistedKeyAssign || targetRow.containsKey(key)){
                posRow[key] = targetRow[key]
            }
        }
        extraKeys.forEach { key ->
            val originSql = this.getOriginSql(tableRow,pos,key)
            if(originSql != null){
                posRow[key] = originSql
            }
        }
        return posRow
    }

    /**
     * 获取列值
     */
    protected fun getOriginSql(tableRow: TableRow, pos: Position, columnName: String): OriginSql?{
        val lowerCaseColumnName = columnName.lowercase()
        val valueMap = this.columnOriginValueMap[lowerCaseColumnName]
        if(valueMap != null && valueMap.containsKey(pos)){
            return OriginSql(valueMap[pos] ?: "NULL")
        }
        val funcMap = this.columnOriginFuncMap[lowerCaseColumnName]
        if(funcMap != null && funcMap.containsKey(pos)){
            return OriginSql(funcMap[pos]?.apply(tableRow) ?: "NULL")
        }
        return null
    }


    /**
     * 获取列值
     */
    fun getColumnValue(row: Map<String, Any?>, columnName: String): String{
        val columnValue = row[columnName]
        if(columnValue is OriginSql){
            return columnValue.originSql
        }
        return sqlGenerator.getColumnValue(row,columnName)
    }



    /**
     * 生成多个column=value,...拼接的字符串
     */
    fun computeColumnJoin(row: Map<String, Any?>,columnList: Collection<String>, joiner : String, pos: Position,isOnlyIncludeExist: Boolean = false ): String {
        val sb = StringJoiner(joiner)
        columnList.forEach {
            if(!isOnlyIncludeExist || row.containsKey(it) ){
                this.getColumnValue(row,it).apply {
                    sb.add(if(pos == Position.VALUE) this else "${sqlGenerator.transformIfIsKeyword(it)} = $this")
                }
            }
        }
        return sb.toString()
    }


    /**
     * 获取额外设置的key
     */
    protected fun getExtraKeys(pos: Position): MutableSet<String> {
        val extraKeys = mutableSetOf<String>()
        this.columnOriginValueMap.forEach {
            if(it.value.containsKey(pos)){
                extraKeys.add(it.key)
            }
        }
        this.columnOriginFuncMap.forEach {
            if(it.value.containsKey(pos)){
                extraKeys.add(it.key)
            }
        }
        return extraKeys
    }
}