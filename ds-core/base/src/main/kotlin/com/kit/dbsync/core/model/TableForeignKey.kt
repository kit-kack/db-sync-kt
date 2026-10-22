// Created by kitkack on 2026/6/29.
package com.kit.dbsync.core.model

import com.kit.dbsync.core.utils.AttrHolder
import com.kit.dbsync.core.utils.Lookup

/**
 * 外键信息
 * @param tableName 表名
 * @param fkName 外键约束名
 * @param columnNameList 外键字段列表
 * @param referencedTableName 引用表名
 * @param referencedColumnNameList 引用字段列表
 * @param deleteRule 删除规则 (CASCADE, SET NULL, RESTRICT, NO ACTION, SET DEFAULT)
 * @param updateRule 更新规则 (CASCADE, SET NULL, RESTRICT, NO ACTION, SET DEFAULT)
 */
class TableForeignKey(
    val tableName: String,
    val fkName: String,
    val columnNameList: List<String>,
    val referencedTableName: String,
    val referencedColumnNameList: List<String>,
    val deleteRule: String?,
    val updateRule: String?,
) {
    val attrs = AttrHolder<TableForeignKey>()

    companion object {
        /**
         * 外键备注
         */
        val COMMON_REMARKS = Lookup<TableForeignKey, String>("外键备注")
    }

    /**
     * 外键差异判断
     * @param ignoreColumnCase 是否忽略外键字段、引用字段的大小写差异
     */
    fun isDiff(other: TableForeignKey, ignoreColumnCase: Boolean = false): Boolean {
        return this.fkName != other.fkName
                || !columnNameListEquals(this.columnNameList, other.columnNameList, ignoreColumnCase)
                || this.referencedTableName != other.referencedTableName
                || !columnNameListEquals(this.referencedColumnNameList, other.referencedColumnNameList, ignoreColumnCase)
                || this.deleteRule != other.deleteRule
                || this.updateRule != other.updateRule
                || this.attrs != other.attrs
    }

    override fun equals(other: Any?): Boolean {
        return when (other) {
            is TableForeignKey -> !isDiff(other)
            else -> false
        }
    }

    override fun hashCode(): Int {
        var result = fkName.hashCode()
        result = 31 * result + columnNameList.hashCode()
        result = 31 * result + referencedTableName.hashCode()
        result = 31 * result + referencedColumnNameList.hashCode()
        result = 31 * result + (deleteRule?.hashCode() ?: 0)
        result = 31 * result + (updateRule?.hashCode() ?: 0)
        result = 31 * result + attrs.hashCode()
        return result
    }

    override fun toString(): String {
        return "TableForeignKey($fkName: $columnNameList -> $referencedTableName($referencedColumnNameList))"
    }
}

/**
 * 比较外键字段列表；[ignoreCase] 为 true 时忽略字段名大小写
 */
private fun columnNameListEquals(
    left: List<String>,
    right: List<String>,
    ignoreCase: Boolean
): Boolean {
    if (left == right) {
        return true
    }
    if (!ignoreCase || left.size != right.size) {
        return false
    }
    return left.indices.all { index -> left[index].equals(right[index], ignoreCase = true) }
}
