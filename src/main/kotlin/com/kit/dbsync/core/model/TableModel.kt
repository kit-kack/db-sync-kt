// Created by kitkack on 2025/7/4.
package com.kit.dbsync.core.model

import org.springframework.context.expression.MapAccessor
import org.springframework.expression.Expression
import org.springframework.expression.spel.support.StandardEvaluationContext


/**
 * 表字段信息
 * @param columnName 字段名
 * @param humanReadableColumnType 类型
 * @param remarks 备注
 */
class TableColumn(val columnName: String, val humanReadableColumnType: String, val remarks: String?)

/**
 * 表信息
 * @param tableName 表名
 * @param tableComment 表注释
 * @param columnList 字段列表
 * @param primaryKeys 主键列表
 */
class Table(val tableName: String,val tableComment: String?, val columnList: List<TableColumn>,val primaryKeys: MutableSet<String>){
    internal val columnTypeLookupMap : Map<String, String> by lazy {
        this.columnList.associate {
            it.columnName to it.humanReadableColumnType
        }
    }
    internal val logicPrimaryKeys = mutableSetOf<String>()

    private val lowerCaseColumnNameLookupSet: Set<String> by lazy {
        this.columnList.map { it.columnName.lowercase() }.toSet()
    }

    fun assertColumnExist(columnName: String) {
        check(this.lowerCaseColumnNameLookupSet.contains(columnName.lowercase())){
            "表${this.tableName}中不存在字段${columnName}"
        }
    }
}

/**
 * 一行数据(对应一个实体)
 */

class Row(val tableRef: Table,val sourceRow: Row? = null) : HashMap<String, Any?>(){
    override fun equals(o: Any?): Boolean {
        // 这里使用父级比较，不比较当前类的一些属性
        return super.equals(o)
    }

    override fun hashCode(): Int {
        return super.hashCode()
    }

    /**
     * 避免SpEl重复生成Context对象
     */
    private val elContext by lazy {
        StandardEvaluationContext(this.sourceRow?: this).also {
            it.addPropertyAccessor(MapAccessor())
        }
    }

    /**
     * 根据SpEl表达式计算结果是否为True
     */
    fun computeElResultAsTrue(condition: Expression): Boolean {
        return condition.getValue(this.elContext, Boolean::class.java) == true
    }
}