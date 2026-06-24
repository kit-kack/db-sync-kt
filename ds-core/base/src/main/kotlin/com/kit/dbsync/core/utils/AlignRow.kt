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
    // find max column count
    val maxColumnCount = rows.maxOf { it.columns.size }
    val strList = List(rows.size) { StringJoiner(delimiter) }
    for (columnIndex in 0 until maxColumnCount) {
        if (columnIndex == maxColumnCount - 1) {
            // the last column don't need to align
            rows.forEachIndexed { rowIndex, row ->
                strList[rowIndex].add(row.columns.getOrNull(columnIndex) ?: "")
            }
        } else {
            // find max column length
            val maxLength = rows.maxOf { it.columns.getOrNull(columnIndex)?.length ?: 0 }
            rows.forEachIndexed { rowIndex, row ->
                val column = row.columns.getOrNull(columnIndex) ?: ""
                strList[rowIndex].add(column.padEnd(maxLength))
            }
        }
    }
    return strList.map { it.toString() }.toMutableList()
}