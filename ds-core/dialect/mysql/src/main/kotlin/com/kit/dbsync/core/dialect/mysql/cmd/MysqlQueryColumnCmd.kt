package com.kit.dbsync.core.dialect.mysql.cmd

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.mysql.utils.MySqlExplicitInfoRemover
import com.kit.dbsync.core.model.DefaultValueNormalizer
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace

private const val MYSQL_QUERY_COLUMN_SQL = """
            select
                table_name,
                column_name,
                column_default,
                is_nullable,
                data_type,
                column_type,
                character_maximum_length,
                character_octet_length,
                numeric_precision,
                numeric_scale,
                datetime_precision,
                extra,
                column_comment,
                generation_expression
            from information_schema.columns
            where table_schema = database()
              and table_name IN (:${TABLE_LIST_PARAM})
            order by table_name,ordinal_position
        """

private val TIME_TYPES = setOf("datetime", "timestamp", "time")
private val TEMPORAL_DEFAULT_TYPES = TIME_TYPES + "date"

class MysqlQueryColumnCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace,
    private val dialect: Dialect
) : Cmd<List<TableColumn>> {
    override fun execute(): List<TableColumn> {
        val list = sqlQuery.query(MYSQL_QUERY_COLUMN_SQL, tableNameSpace.toMap())
        return list.map { row ->
            // 处理 extra 字段（如 auto_increment）
            val extra = MapUtil.getStr(row, "extra")
            val isAutoIncrement = extra?.contains("auto_increment", ignoreCase = true) ?: false


            val dataType = MapUtil.getStr(row, "data_type")
            val datetimePrecision = MapUtil.getInt(row, "datetime_precision", -1)
            val columnType = TableColumnType(
                name = dataType,
                precision = MapUtil.getInt(
                    row, "character_maximum_length", MapUtil.getInt(
                        row, "numeric_precision",
                        datetimePrecision
                    )
                ),
                // 时间类型的小数秒精度记录在 datetime_precision 中，numeric_scale 恒为 null；
                // 若沿用 numeric_scale，时间类型的 scale 会一直是 -1，生成 DML 时字面量被截断到秒，
                // 导致数据差异永远无法收敛（每次同步都重复生成同一条 UPDATE）
                scale = if (dataType != null && dataType.lowercase() in TIME_TYPES) {
                    datetimePrecision
                } else {
                    MapUtil.getInt(row, "numeric_scale", -1)
                },
                charOctetLength = MapUtil.getInt(row, "character_octet_length", -1),
                realType = MapUtil.getStr(row, "column_type"),
                isAutoIncrement = isAutoIncrement
            )


            // 解析生成列类型
            val generatedColumnType = when {
                extra?.contains("VIRTUAL GENERATED", ignoreCase = true) == true -> GeneratedColumnType.VIRTUAL
                extra?.contains("STORED GENERATED", ignoreCase = true) == true -> GeneratedColumnType.STORED
                else -> GeneratedColumnType.NONE
            }

            val expr = MapUtil.getStr(row, "generation_expression")
                ?.takeIf { it != "null" && it.isNotEmpty() }
                ?.let { MySqlExplicitInfoRemover.removeExplicitType(it) }

            val rawDefault = MapUtil.getStr(row, "column_default")?.takeIf { it != "null" && it.isNotEmpty() }
            // MySQL 8 的表达式默认值（含 CURRENT_TIMESTAMP）在 EXTRA 中标记 DEFAULT_GENERATED；
            // 旧版本可能缺少该标记，时间类型上的函数默认值再按原文兜底识别
            val isExpressionDefault = (extra?.contains("DEFAULT_GENERATED", ignoreCase = true) ?: false) || (
                rawDefault != null && dataType != null &&
                    dataType.lowercase() in TEMPORAL_DEFAULT_TYPES &&
                    DefaultValueNormalizer.isMysqlTemporalFunctionDefault(rawDefault)
            )

            TableColumn(
                tableName = MapUtil.getStr(row, "table_name"),
                columnName = MapUtil.getStr(row, "column_name"),
                columnType = columnType,
                nonNull = MapUtil.getStr(row, "is_nullable") == "NO",
                defaultEl = rawDefault,
                remarks = MapUtil.getStr(row, "column_comment")?.takeIf { it != "null" },
                expr = expr?.let { QuoteStr.newQuoteStr(it, dialect) },
                isAutoIncrement = isAutoIncrement,
                generatedColumnType = generatedColumnType,
                compareDefaultEl = DefaultValueNormalizer.mysqlDefaultKey(rawDefault, isExpressionDefault),
            )

        }
    }
}
