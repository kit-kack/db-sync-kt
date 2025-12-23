package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.getColumnValue
import com.kit.dbsync.core.gen.result.support.GroupifyItem
import com.kit.dbsync.core.gen.result.support.OriginSql
import com.kit.dbsync.core.gen.result.support.OriginSqlSupplier
import com.kit.dbsync.core.gen.result.support.ValueSupplier
import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.RowImpl
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.utils.None
import com.kit.dbsync.core.utils.Option
import com.kit.dbsync.core.utils.Some
import java.util.*


/**
 * SqlBuilder修改回调
 */
typealias SqlBuilderCallback = (SqlBuilder) -> Unit

/**
 * SQL语句位置
 */
enum class Position {
    /**
     * 值
     */
    VALUE,

    /**
     * set赋值
     */
    SET_ASSIGN,

    /**
     * where条件
     */
    WHERE_CONDITION
}

/**
 * 表数据转换为取数源的回调
 */
internal typealias MappingToPosRow = (TableRow, Position) -> Row


/**
 * 基本的SQL语句构建器
 */
@Suppress("unused")
abstract class SqlBuilder(val sqlGenerator: SqlGenerator) {
    protected val lowerColumnContextMap = mutableMapOf<String, MutableMap<Position, Any?>>()
    var prefixBuilder: SqlBuilder? = null
    var suffixBuilder: SqlBuilder? = null
    var delegatedBuilder: SqlBuilder? = null
    var mapToPosRow: MappingToPosRow? = null

    fun supplyValue(pos: Position, column: String, value: Any?){
        this.lowerColumnContextMap.computeIfAbsent(column.lowercase()){
            mutableMapOf()
        }[pos] = value
    }
    fun supplyValue(pos: Position, column: String, valueSupplier: ValueSupplier){
        this.lowerColumnContextMap.computeIfAbsent(column.lowercase()){
            mutableMapOf()
        }[pos] = valueSupplier
    }
    fun supplySql(pos: Position, column: String, originSql: String){
        this.lowerColumnContextMap.computeIfAbsent(column.lowercase()){
            mutableMapOf()
        }[pos] = OriginSql(originSql)
    }

    fun supplySql(pos: Position, column: String, originSqlSupplier: OriginSqlSupplier){
        this.lowerColumnContextMap.computeIfAbsent(column.lowercase()){
            mutableMapOf()
        }[pos] = originSqlSupplier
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
    fun getAllLowCaseColumnNames(): MutableSet<String> {
        return sqlGenerator.table.lowerColumnNameLookupMap.keys.toMutableSet()
    }


    fun mapToPosRowList(tableRowList: Collection<TableRow>, pos: Position, lowerBaseKeys: Collection<String>, allowNonExistedKeyAssign: Boolean = true): List<Row>{
        val posRowList = mutableListOf<Row>()
        val lowerExtraKeys = this.getLowerExtraKey(pos)
        tableRowList.forEach { row ->
            posRowList.add(this.computedPosRow(row,pos,lowerBaseKeys,allowNonExistedKeyAssign,lowerExtraKeys))
        }
        return posRowList
    }

    /**
     * tableRow转换为posRow
     */
    protected fun computedPosRow(tableRow: TableRow, pos: Position,lowerBaseKeys: Collection<String>,allowNonExistedKeyAssign: Boolean,lowerExtraKeys: Collection<String>): Row {
        val posRow = RowImpl()
        val targetRow = if(this.mapToPosRow != null){
            this.mapToPosRow!!.invoke(tableRow,pos)
        }else{
            tableRow
        }
        // 塞值
        lowerBaseKeys.forEach { key ->
            if(allowNonExistedKeyAssign || targetRow.containsKey(key)){
                posRow[key] = targetRow[key]
            }
        }
        lowerExtraKeys.forEach { key ->
            val originSql = this.getOriginSql(tableRow,pos,key)
            if(originSql is Some){
                posRow[key] = originSql.get()
            }
        }
        return posRow
    }

    /**
     * 获取列值
     */
    protected fun getOriginSql(tableRow: TableRow, pos: Position, columnName: String): Option<Any?>{
        val lowerCaseColumnName = columnName.lowercase()

        val contextMap = this.lowerColumnContextMap[lowerCaseColumnName]
        if(contextMap != null && contextMap.containsKey(pos)){
            val value = when(val context = contextMap[pos]){
                is OriginSqlSupplier -> OriginSql(context.supply(tableRow))
                is ValueSupplier -> context.supply(tableRow)
                else -> context
            }
            return Some(value)
        }
        return None
    }


    /**
     * 获取列值
     */
    fun getColumnValue(row: Map<String, Any?>, lowerColumnName: String): String{
        val columnValue = row[lowerColumnName]
        if(columnValue is OriginSql){
            return columnValue.originSql
        }
        return sqlGenerator.getColumnValue(row,lowerColumnName)
    }



    /**
     * 生成多个column=value,...拼接的字符串
     */
    fun computeColumnJoin(row: Map<String, Any?>,lowerColumnList: Collection<String>, joiner : String, pos: Position,isOnlyIncludeExist: Boolean = false ): String {
        val sb = StringJoiner(joiner)
        lowerColumnList.forEach {
            if(!isOnlyIncludeExist || row.containsKey(it) ){
                this.getColumnValue(row,it).apply {
                    sb.add(if(pos == Position.VALUE) this else "${sqlGenerator.transformIfIsKeyword(sqlGenerator.table.getOriginColumnName(it))} = $this")
                }
            }
        }
        return sb.toString()
    }


    /**
     * 获取额外设置的key
     */
    protected fun getLowerExtraKey(pos: Position): MutableSet<String> {
        val extraKeys = mutableSetOf<String>()
        this.lowerColumnContextMap.forEach {
            if(it.value.containsKey(pos)){
                // 本身key就是小写，所以不用转小写
                extraKeys.add(it.key)
            }
        }
        return extraKeys
    }


    /**
     * 覆盖默认小写列set
     */
    protected fun overrideLowerColumnSet(lowerColumnSet: MutableSet<String>, columnNames: Array<out String>){
        columnNames.forEach {
            sqlGenerator.table.assertColumnExist(it)
        }
        lowerColumnSet.clear()
        lowerColumnSet.addAll(columnNames.map {
            it.lowercase()
        })
    }


    /**
     * 对分组元素拼接行字符串转换
     */
    fun List<GroupifyItem>.joinToLineString(lowerAllKeySet: Set<String>, callback: (groupifyItem: GroupifyItem, normal: Boolean, originRemainKey: String?) -> String): String{
        return this.joinToString("\n") { groupifyItem ->
            // 如果没有共同项或者组下只有一个元素，将使用普通的方式
            val normal: Boolean = groupifyItem.commonKeys == null || groupifyItem.tableRowList.size == 1
            if(!normal){
                val remainKeySet = lowerAllKeySet.subtract(groupifyItem.commonKeys.toSet())
                val remainKey = sqlGenerator.table.getOriginColumnName(remainKeySet.first())
                callback(groupifyItem, false, remainKey)
            }else{
                callback(groupifyItem, true,  null)
            }
        }
    }

    /**
     * 转换keyword样式
     */
    fun style(lowerKeywords: String) = sqlGenerator.style(lowerKeywords)
}
