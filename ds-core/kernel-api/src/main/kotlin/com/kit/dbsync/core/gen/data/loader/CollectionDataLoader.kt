// Created by kitkack on 2026/9/10.
package com.kit.dbsync.core.gen.data.loader

import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.utils.ValueCmpHelper
import com.kit.dbsync.core.utils.ValueEqualsHelper

/**
 * 基于内存集合的数据加载器
 *
 * 用于数据已经在内存中的场景（如手动传入的数据行），对外行为与[DefaultDataLoader]保持一致：
 * - [withOrder] / [withFilter] 均返回新的加载器实例，原实例不受影响
 * - [withCondition] 不支持：数据已在内存中，无法解析sql条件，调用会抛出异常
 * - 排序与等值判定分别使用[ValueCmpHelper]/[ValueEqualsHelper]，
 *   与数据差异对比时主键的归并比较语义一致
 * - 排序稳定，多列排序按顺序依次比较
 * - [fetch] 直接返回集合的迭代器，不拷贝数据
 *
 * @param rowList 行数据集合
 */
class CollectionDataLoader(private val rowList: Collection<TableRow>) : DataLoader() {


    /**
     * 按指定列的升序对数据排序，返回新的加载器
     *
     * 多次调用时后追加的排序字段优先级更高（依赖排序的稳定性）
     */
    override fun doWithOrder(columns: Collection<String>): DataLoader {
        val orderColumns = columns.map { it.trim() }.filter { it.isNotEmpty() }
        if (orderColumns.isEmpty()) {
            return this
        }
        val comparator = Comparator<TableRow> { left, right ->
            var compared = 0
            for (column in orderColumns) {
                compared = ValueCmpHelper.canCompare(left.columnValue(column), right.columnValue(column))
                if (compared != 0) {
                    break
                }
            }
            compared
        }
        return CollectionDataLoader(rowList.sortedWith(comparator))
    }

    /**
     * 按指定列对数据做等值过滤，返回新的加载器
     *
     * 过滤条件与[DefaultDataLoader.doWithFilter]一致：每一列的取值都需要与[row]中对应值相等，
     * 行中值为null（或该行不存在这一列）时按null进行匹配
     */
    override fun doWithFilter(columns: Collection<String>, row: Row): DataLoader {
        if (columns.isEmpty()) {
            return this
        }
        return CollectionDataLoader(
            rowList.filter { tableRow ->
                columns.all { columnName ->
                    ValueEqualsHelper.canEquals(tableRow.columnValue(columnName), row.columnValue(columnName))
                }
            }
        )
    }

    override fun count(): Long {
        return rowList.size.toLong()
    }

    /**
     * 数据已在内存中，直接返回集合的迭代器
     */
    override fun fetch(): Iterator<TableRow> {
        return rowList.iterator()
    }
}


/**
 * 读取行数据中指定列的值（兼容大小写列名）
 */
private fun Row.columnValue(columnName: String): Any? {
    return this[columnName] ?: this[columnName.lowercase()]
}
