// Created by kitkack on 2025/11/30.
package com.kit.dbsync.core.config.rule.impl.utils

import com.kit.dbsync.core.model.Table

private const val ALL_MAGIC_VALUE = "<ALL>"

/**
 * 一些规则参数是指定一些列的格式，该方法支持解析下列格式：
 * - `a,b` 表示a列和b列
 * - `<ALL>` 表示所有列
 * - `!a,!b` 表示除了a列和b列之外的所有列
 *
 * 该方法解析上述格式，并返回相应列的小写格式
 */
internal fun parseParamAsMultiLowerColumns(param: String, table: Table): List<String> {
    if (ALL_MAGIC_VALUE.equals(param, ignoreCase = true)) {
        return table.columnList.map { it.columnName.lowercase() }
    }
    val excludeColumnSet = mutableSetOf<String>()
    val lowerColumnList = mutableListOf<String>()

    param.split(",").forEach {
        var columnName = it.trim().lowercase()
        val isExclude = columnName.startsWith("!")
        if (isExclude) {
            columnName = columnName.substring(1)
        }
        table.assertColumnExist(columnName)
        if (isExclude) {
            excludeColumnSet.add(columnName)
        } else {
            lowerColumnList.add(columnName)
        }
    }

    if (excludeColumnSet.isNotEmpty()) {
        table.columnList.forEach { column ->
            val lowercaseColumnName = column.columnName.lowercase()
            if (!excludeColumnSet.contains(lowercaseColumnName) && !lowerColumnList.contains(lowercaseColumnName)) {
                lowerColumnList.add(lowercaseColumnName)
            }
        }
    }

    return lowerColumnList
}