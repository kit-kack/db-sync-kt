// Created by kitkack on 2025/11/29.
package com.kit.dbsync.core.model

import com.kit.dbsync.core.utils.AttrHolder
import org.springframework.context.expression.MapAccessor
import org.springframework.expression.Expression
import org.springframework.expression.spel.support.StandardEvaluationContext
import org.springframework.util.Assert

typealias RowMap = MutableMap<String, Any?>

/**
 * 一行数据
 */
interface Row : RowMap {
    val attrs: AttrHolder<Row>
}

/**
 * 空行数据，只是用于记录内部的属性
 */
class LiteRow : Row {
    override val attrs = AttrHolder<Row>()

    override fun containsKey(key: String) = false
    override fun containsValue(value: Any?) = false
    override fun get(key: String) = null
    override fun isEmpty() = true
    override fun clear() {}
    override fun put(key: String, value: Any?) = null
    override fun putAll(from: Map<out String, Any?>) {}
    override fun remove(key: String) = null
    override val entries: MutableSet<MutableMap.MutableEntry<String, Any?>> = mutableSetOf()
    override val keys: MutableSet<String> = mutableSetOf()
    override val values: MutableCollection<Any?> = mutableListOf()
    override val size: Int = 0
}

/**
 * 基本的一行数据
 */
open class RowImpl : HashMap<String, Any?>(), Row {
    override fun equals(other: Any?): Boolean {
        // 这里使用父级比较，不比较当前类的一些属性
        return super.equals(other)
    }

    override fun hashCode(): Int {
        return super.hashCode()
    }

    override val attrs = AttrHolder<Row>()
}


/**
 * 一行表数据(对应一个实体)
 */

class TableRow(val tableRef: Table, val sourceTableRow: TableRow? = null) : RowImpl() {
    override fun equals(other: Any?): Boolean {
        // 这里使用父级比较，不比较当前类的一些属性
        return super.equals(other)
    }

    override fun hashCode(): Int {
        return super.hashCode()
    }

    /**
     * 避免SpEl重复生成Context对象
     */
    private val elContext by lazy {
        StandardEvaluationContext(this.sourceTableRow ?: this).also {
            it.addPropertyAccessor(MapAccessor())
        }
    }

    /**
     * 根据SpEl表达式计算结果是否为True
     */
    fun computeElResultAsTrue(condition: Expression): Boolean {
        return condition.getValue(this.elContext, Boolean::class.java) == true
    }


    /**
     * 将数据按主键进行分组
     */
    internal val mappingKey by lazy {
        val primaryKeys = tableRef.lowerLogicPrimaryKeys.also {
            Assert.notEmpty(
                it,
                "表${tableRef.tableName}没有配置主键，无法进行数据对比（推荐使用全覆盖方式更新数据，或者在配置文件指定主键）"
            )
        }
        primaryKeys.joinToString(Char.MAX_VALUE + "") {
            this[it].toString()
        }
    }
}