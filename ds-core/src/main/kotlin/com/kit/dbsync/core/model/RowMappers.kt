// Created by kitkack on 2025/7/4.
package com.kit.dbsync.core.model

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.model.type.TypeMappingHelper
import org.springframework.jdbc.core.ColumnMapRowMapper
import org.springframework.jdbc.core.RowMapper
import java.sql.DatabaseMetaData
import java.sql.ResultSet
import java.sql.SQLException
import java.sql.Types

/**
 * 行数据解析
 */
internal class TableColumnRowMapper(
    private val typeMappingHelper: TypeMappingHelper,
    private val sourceDialect: String,
    private val sourceDialectInstance: Dialect
) : RowMapper<TableColumn> {
    /**
     * 映射转换
     */
    @Throws(SQLException::class)
    override fun mapRow(rs: ResultSet, rowNum: Int): TableColumn {
        val lowerResultMap = LowercaseColumnMapRowMapper.INSTANCE.mapRow(rs, rowNum)
        val columnName = MapUtil.getStr(lowerResultMap, "column_name")
        val remarks = MapUtil.getStr(lowerResultMap, "remarks")

        val columnType = TableColumnType(
            MapUtil.getStr(lowerResultMap, "type_name"),
            MapUtil.getInt(lowerResultMap, "column_size", -1),
            MapUtil.getInt(lowerResultMap, "decimal_digits", -1),
            MapUtil.getInt(lowerResultMap, "char_octet_length", -1),
        )
        columnType.humanReadableType = typeMappingHelper.convertType(columnType, sourceDialect)


        val defaultEl = MapUtil.getStr(lowerResultMap, "column_def")?.let {
            if (it.startsWith("'") && it.endsWith("'")) {
                it
            } else {
                // 判断数据类型是否为数字
                val sqlType = MapUtil.getInt(lowerResultMap, "data_type", -999999)
                when (sqlType) {
                    Types.BIT, Types.TINYINT, Types.SMALLINT, Types.INTEGER, Types.BIGINT, Types.FLOAT, Types.REAL, Types.DOUBLE, Types.NUMERIC, Types.DECIMAL -> {
                        it
                    }

                    else -> "'$it'"
                }

            }
        }

        return sourceDialectInstance.optimizeTableColumn(
            TableColumn(
                columnName,
                columnType,
                MapUtil.getInt(lowerResultMap, "nullable", -1) == DatabaseMetaData.typeNoNulls,
                defaultEl,
                remarks
            ), lowerResultMap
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
internal class LowercaseColumnMapRowMapper : ColumnMapRowMapper() {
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