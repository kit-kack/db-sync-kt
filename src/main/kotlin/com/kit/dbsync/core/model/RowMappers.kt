// Created by kitkack on 2025/7/4.
package com.kit.dbsync.core.model

import org.springframework.jdbc.core.ColumnMapRowMapper
import org.springframework.jdbc.core.RowMapper
import java.sql.ResultSet
import java.sql.SQLException
import java.util.*

/**
 * 行数据解析
 */
internal class TableColumnRowMapper : RowMapper<TableColumn> {
    /**
     * 映射转换
     */
    @Throws(SQLException::class)
    override fun mapRow(rs: ResultSet, rowNum: Int): TableColumn {
        val columnName = rs.getString("COLUMN_NAME")
        val typeName = rs.getString("TYPE_NAME")
        val decimalDigits = rs.getInt("DECIMAL_DIGITS")
        val remarks = rs.getString("REMARKS")
        val columnSize = rs.getInt("COLUMN_SIZE")
        return TableColumn(
            columnName,
            getHumanReadableColumnType(typeName, columnSize, decimalDigits),
            remarks
        )
    }

    private fun getHumanReadableColumnType(typeName: String, columnSize: Int, decimalDigits: Int): String {
        return when (val lowerTypeName = typeName.lowercase(Locale.getDefault())) {
            "numeric", "decimal" -> "decimal($columnSize,$decimalDigits)"
            "date" -> "date"
            "timestamp" -> "timestamp($decimalDigits)"
            "char", "varchar", "bpchar", "varchar2", "char2", "bpchar2", "nchar", "nvarchar", "nchar2", "nvarchar2","bit" -> "$lowerTypeName($columnSize)"
            else -> lowerTypeName
        }
    }
}

/**
 * 主键转换
 */
internal class TablePrimaryKeyRowMapper : RowMapper<String> {
    @Throws(SQLException::class)
    override fun mapRow(rs: ResultSet, rowNum: Int): String {
        return rs.getString("COLUMN_NAME")
    }
}


/**
 * 转小写列名存储的行数据解析
 */
internal class LowercaseColumnMapRowMapper: ColumnMapRowMapper(){
    override fun getColumnKey(columnName: String): String {
        return columnName.lowercase()
    }

    override fun createColumnMap(columnCount: Int): Map<String?, Any?> {
        return mutableMapOf()
    }

    companion object{
        val INSTANCE = LowercaseColumnMapRowMapper()
    }
}