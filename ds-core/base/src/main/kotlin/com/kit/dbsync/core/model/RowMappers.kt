// Created by kitkack on 2025/7/4.
package com.kit.dbsync.core.model

import org.springframework.jdbc.core.ColumnMapRowMapper
import org.springframework.jdbc.core.RowMapper
import java.sql.ResultSet
import java.sql.SQLException

///**
// * 行数据解析
// */
//internal class TableColumnRowMapper(
//    private val typeMappingHelper: TypeMappingHelper,
//    private val sourceDialect: String,
//    private val sourceDialectInstance: Dialect
//) : RowMapper<TableColumn> {
//    /**
//     * 映射转换
//     */
//    @Throws(SQLException::class)
//    override fun mapRow(rs: ResultSet, rowNum: Int): TableColumn {
//        val lowerResultMap = LowercaseColumnMapRowMapper.INSTANCE.mapRow(rs, rowNum)
//        val columnName = MapUtil.getStr(lowerResultMap, "column_name")
//        val remarks = MapUtil.getStr(lowerResultMap, "remarks")
//
//        val columnType = TableColumnType(
//            MapUtil.getStr(lowerResultMap, "type_name"),
//            MapUtil.getInt(lowerResultMap, "column_size", -1),
//            MapUtil.getInt(lowerResultMap, "decimal_digits", -1),
//            MapUtil.getInt(lowerResultMap, "char_octet_length", -1),
//        )
//        columnType.humanReadableType = typeMappingHelper.convertType(columnType, sourceDialect)
//
//
//        val defaultEl = MapUtil.getStr(lowerResultMap, "column_def")
//        return sourceDialectInstance.optimizeTableColumn(
//            TableColumn(
//                columnName = columnName,
//                columnType = columnType,
//                nonNull = MapUtil.getInt(lowerResultMap, "nullable", -1) == DatabaseMetaData.typeNoNulls,
//                defaultEl = defaultEl,
//                remarks = remarks,
//                expr = null,
//                isAutoIncrement = false
//            ), lowerResultMap
//        )
//
//    }
//}

/**
 * 主键转换
 */
internal class TablePrimaryKeyRowMapper : RowMapper<Pair<String, Short>> {
    @Throws(SQLException::class)
    override fun mapRow(rs: ResultSet, rowNum: Int): Pair<String, Short> {
        return rs.getString("COLUMN_NAME") to rs.getShort("KEY_SEQ")
    }
}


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