// Created by kitkack on 2025/7/4.
package com.kit.dbsync.core.model

import org.springframework.jdbc.core.ColumnMapRowMapper


/**
 * 转小写列名存储的行数据解析
 */
class LowercaseColumnMapRowMapper : ColumnMapRowMapper() {
    override fun getColumnKey(columnName: String): String {
        return columnName.lowercase()
    }

    override fun createColumnMap(columnCount: Int): Map<String?, Any?> {
        return mutableMapOf()
    }

    companion object {
        val INSTANCE = LowercaseColumnMapRowMapper()
    }
}