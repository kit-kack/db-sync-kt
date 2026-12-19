// Created by kitkack on 2026/6/21.
package com.kit.dbsync.core.dialect.postgresql.cmd

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.postgresql.utils.PgExplicitTypeRemover
import com.kit.dbsync.core.model.DefaultValueNormalizer
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.query.*


private const val PG_QUERY_COLUMN_SQL = """
    SELECT
        c.table_name,
        c.column_name,
        c.data_type,
        c.character_maximum_length,
        coalesce(c.numeric_precision, c.datetime_precision, c.interval_precision) as precision,
        c.numeric_scale as scale,
        c.numeric_scale,
        c.datetime_precision,
        c.interval_type,
        c.interval_precision,
        c.is_nullable,
        c.column_default,
        pg_catalog.col_description(pgc.oid, a.attnum) as comment,
        a.attgenerated as generated_type,
        pg_get_expr(ad.adbin, ad.adrelid) as generation_expr
    FROM information_schema.columns c
    JOIN pg_catalog.pg_class pgc ON pgc.relname = c.table_name
    JOIN pg_catalog.pg_attribute a ON a.attrelid = pgc.oid AND a.attname = c.column_name
    LEFT JOIN pg_attrdef ad ON ad.adrelid = pgc.oid AND ad.adnum = a.attnum
    WHERE c.table_schema = :${SCHEMA_PARAM}
      AND c.table_name IN (:${TABLE_LIST_PARAM})
    ORDER BY c.table_name, c.ordinal_position
"""

class PgQueryColumnCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace,
    private val dialect: Dialect
) :
    Cmd<List<TableColumn>> {

    override fun execute(): List<TableColumn> {
        val list = sqlQuery.query(
            PG_QUERY_COLUMN_SQL, tableNameSpace.toMap()
        )
        return list.map { row ->

            val defVal = MapUtil.getStr(row, "column_default")?.let {
                if (it.isEmpty()) null else PgExplicitTypeRemover.removeExplicitType(it)
            }?.takeIf { it.isNotEmpty() && it != "null" }
            val dataType = getFinalDataType(MapUtil.getStr(row, "data_type"), defVal)

            // 检查是否为 serial 类型
            val isSerial = dataType.contains("serial", ignoreCase = true)
            val defaultEl = if (isSerial) {
                // serial字段不需要设置默认值
                null
            } else {
                defVal
            }

            val columnType = TableColumnType(
                name = dataType,
                precision = MapUtil.getInt(row, "character_maximum_length", -1)
                    .takeIf { it != -1 } ?: MapUtil.getInt(row, "precision", -1),
                // 时间类型的小数秒精度在 datetime_precision 中，numeric_scale 为 null；
                // 统一由 datetime_precision 填充 scale，避免后续新增时间格式化时误用 -1
                scale = if (dataType.contains("time", ignoreCase = true)) {
                    MapUtil.getInt(row, "datetime_precision", -1)
                } else {
                    MapUtil.getInt(row, "scale", -1)
                },
                charOctetLength = -1,
                isAutoIncrement = isSerial
            )



            // 解析生成列类型 (PostgreSQL 12+ 支持 STORED 生成列, 's' 表示 STORED)
            val generatedType = when (MapUtil.getStr(row, "generated_type")) {
                "s" -> GeneratedColumnType.STORED
                else -> GeneratedColumnType.NONE
            }

            // 获取生成列表达式
            val expr = MapUtil.getStr(row, "generation_expr")?.let {
                if (it.isEmpty() || it == "null") null else it
            }?.let { QuoteStr.newQuoteStr(it, dialect) }

            TableColumn(
                tableName = MapUtil.getStr(row, "table_name"),
                columnName = MapUtil.getStr(row, "column_name"),
                columnType = columnType,
                nonNull = MapUtil.getStr(row, "is_nullable") == "NO",
                defaultEl = defaultEl,
                remarks = MapUtil.getStr(row, "comment"),
                expr = expr,
                isAutoIncrement = isSerial,
                generatedColumnType = generatedType,
                compareDefaultEl = DefaultValueNormalizer.sqlExpressionDefaultKey(defaultEl),
            )
        }
    }


    /**
     * 获取最终的数据类型
     * 这里需要处理serial场景
     */
    private fun getFinalDataType(dataType: String, defVal: String?): String {
        // 参考postgres驱动实现
        if (defVal != null && defVal.contains("nextval(")) {
            return when (dataType) {
                "int4", "integer", "int" -> "serial"
                "int8", "bigint" -> "bigserial"
                "int2", "smallint" -> "smallserial"
                else -> dataType
            }
        }
        return dataType
    }
}
