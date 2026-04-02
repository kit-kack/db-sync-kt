package com.kit.dbsync.core.result.builder


import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.support.GroupifyItem
import java.util.function.Consumer


/**
 * SqlBuilder修改回调
 */
typealias SqlBuilderCallback = Consumer<SqlBuilder>


/**
 * 基本的SQL语句构建器
 */
@Suppress("unused")
abstract class SqlBuilder(val sqlGenerator: SqlGenerator) {

    var prefixBuilder: SqlBuilder? = null
    var suffixBuilder: SqlBuilder? = null
    var delegatedBuilder: SqlBuilder? = null


    /**
     * 构建完整SQL（包含前缀、委托和后缀构建器）。
     * 公开以供跨模块的方言实现使用。
     */
    fun allBuild(): String {
        val prefixSql = this.prefixBuilder?.allBuild()
        val sql = if (this.delegatedBuilder != null) this.delegatedBuilder!!.allBuild() else this.build()
        val suffixSql = this.suffixBuilder?.allBuild()
        return listOfNotNull(prefixSql, sql, suffixSql).joinToString("\n")
    }


    /**
     * 生成当前SQL语句。
     * 公开以供跨模块的方言实现覆盖。
     */
    abstract fun build(): String


    /**
     * 获取所有列名
     */
    fun getAllLowCaseColumnNames(): MutableSet<String> {
        return sqlGenerator.table.lowerColumnNameLookupMap.keys.toMutableSet()
    }


    /**
     * 覆盖默认小写列set
     */
    protected fun overrideLowerColumnSet(lowerColumnSet: MutableSet<String>, columnNames: Array<out String>) {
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
    fun List<GroupifyItem>.joinToLineString(
        lowerAllKeySet: Set<String>,
        callback: (groupifyItem: GroupifyItem, normal: Boolean, originRemainKey: String?) -> String
    ): String {
        return this.joinToString("\n") { groupifyItem ->
            // 如果没有共同项或者组下只有一个元素，将使用普通的方式
            val normal: Boolean = groupifyItem.commonKeys == null || groupifyItem.tableRowList.size == 1
            if (!normal) {
                val remainKeySet = lowerAllKeySet.subtract(groupifyItem.commonKeys.toSet())
                val remainKey = sqlGenerator.table.getOriginColumnName(remainKeySet.first())
                callback(groupifyItem, false, remainKey)
            } else {
                callback(groupifyItem, true, null)
            }
        }
    }

    /**
     * 转换keyword样式
     */
    fun style(lowerKeywords: String) = sqlGenerator.style(lowerKeywords)
}