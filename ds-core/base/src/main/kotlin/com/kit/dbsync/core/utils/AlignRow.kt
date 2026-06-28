package com.kit.dbsync.core.utils

import java.util.*

class AlignRow {
    internal val columns = mutableListOf<String>()

    fun column(value: String): AlignRow {
        columns.add(value)
        return this
    }


    fun column(boolean: Boolean, supplier: () -> String): AlignRow {
        if (boolean) {
            columns.add(supplier())
        } else {
            columns.add("")
        }
        return this
    }


    companion object {

        fun of(): AlignRow {
            return AlignRow()
        }
    }
}

fun List<AlignRow>.toAlignedStrList(delimiter: String = " "): MutableList<String> {
    val rows = this
    // 这里需要先移除 所有行都为空的列
    val maxColumnCount = rows.maxOf { it.columns.size }
    val newRows = List(rows.size) { AlignRow() }
    for (columnIndex in 0 until maxColumnCount) {
        val canPass = rows.all { row -> row.columns.getOrNull(columnIndex).isNullOrEmpty() }
        if (canPass) {
            continue
        }
        newRows.forEachIndexed { index, newRow ->
            newRow.column(rows[index].columns.getOrNull(columnIndex) ?: "")
        }
    }


    // find max column count
    val newMaxColumnCount = newRows.maxOf { it.columns.size }
    val strList = List(newRows.size) { StringJoiner(delimiter) }
    for (columnIndex in 0 until newMaxColumnCount) {
        if (columnIndex == newMaxColumnCount - 1) {
            // the last column don't need to align
            newRows.forEachIndexed { rowIndex, row ->
                strList[rowIndex].add(row.columns.getOrNull(columnIndex) ?: "")
            }
        } else {
            // find max column length
            val maxLength = newRows.maxOf { it.columns.getOrNull(columnIndex)?.length ?: 0 }
            newRows.forEachIndexed { rowIndex, row ->
                val column = row.columns.getOrNull(columnIndex) ?: ""
                strList[rowIndex].add(column.padEnd(maxLength))
            }
        }
    }
    return strList.map { it.toString().trimEnd() }.toMutableList()
}