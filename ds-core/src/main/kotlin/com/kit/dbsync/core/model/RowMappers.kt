// Created by kitkack on 2025/7/4.
package com.kit.dbsync.core.model

import com.kit.dbsync.core.config.ConfigFlyweight
import org.springframework.jdbc.core.ColumnMapRowMapper
import org.springframework.jdbc.core.RowMapper
import java.sql.DatabaseMetaData
import java.sql.ResultSet
import java.sql.SQLException

/**
 * 行数据解析
 */
internal class TableColumnRowMapper(private val configFlyweight: ConfigFlyweight, private val sourceDialect: String) : RowMapper<TableColumn> {
    /**
     * 映射转换
     */
    @Throws(SQLException::class)
    override fun mapRow(rs: ResultSet, rowNum: Int): TableColumn {
        val allMap = LowercaseColumnMapRowMapper.INSTANCE.mapRow(rs, rowNum)
        val columnName = rs.getString("COLUMN_NAME")
        val remarks = rs.getString("REMARKS")

        val columnType = TableColumnType(
            rs.getString("TYPE_NAME"),
            rs.getInt("NULLABLE") == DatabaseMetaData.typeNoNulls,
            rs.getInt("COLUMN_SIZE"),
            rs.getInt("DECIMAL_DIGITS"),
            rs.getInt("CHAR_OCTET_LENGTH")
        )
        columnType.humanReadableType = configFlyweight.typeMappingHelper.convertType(columnType, sourceDialect)

        return TableColumn(
            columnName,
            columnType,
            remarks
        )
    }
}

/**
 * 主键转换
 */
internal class TablePrimaryKeyRowMapper : RowMapper<Pair<String, String>> {
    @Throws(SQLException::class)
    override fun mapRow(rs: ResultSet, rowNum: Int): Pair<String, String> {
        return rs.getString("COLUMN_NAME") to rs.getString("PK_NAME")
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
