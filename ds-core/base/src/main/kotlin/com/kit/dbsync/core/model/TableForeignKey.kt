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

    override fun equals(other: Any?): Boolean {
        return when (other) {
            is TableForeignKey -> {
                this.fkName == other.fkName
                        && this.columnNameList == other.columnNameList
                        && this.referencedTableName == other.referencedTableName
                        && this.referencedColumnNameList == other.referencedColumnNameList
                        && this.deleteRule == other.deleteRule
                        && this.updateRule == other.updateRule
                        && this.attrs == other.attrs
            }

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
