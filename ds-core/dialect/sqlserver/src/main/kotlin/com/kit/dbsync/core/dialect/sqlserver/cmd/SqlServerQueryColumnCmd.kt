package com.kit.dbsync.core.dialect.sqlserver.cmd

import cn.hutool.core.map.MapUtil
import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.DefaultValueNormalizer
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.utils.asTrue

private const val SQLSERVER_QUERY_COLUMN_SQL = """
    SELECT t.name AS table_name,
           c.name AS column_name,
           CASE WHEN ty.is_user_defined = 1 THEN TYPE_NAME(c.system_type_id) ELSE ty.name END AS data_type,
           c.max_length,
           c.precision,
           c.scale,
           c.is_nullable,
           c.is_identity,
           c.is_computed,
           cc.is_persisted,
           dc.definition AS default_definition,
           cc.definition AS computed_definition,
           CAST(ep.value AS nvarchar(max)) AS comment
    FROM sys.columns c
    JOIN sys.tables t ON t.object_id = c.object_id
    JOIN sys.schemas s ON s.schema_id = t.schema_id
    JOIN sys.types ty ON ty.user_type_id = c.user_type_id
    LEFT JOIN sys.default_constraints dc ON dc.object_id = c.default_object_id
    LEFT JOIN sys.computed_columns cc ON cc.object_id = c.object_id AND cc.column_id = c.column_id
    LEFT JOIN sys.extended_properties ep
           ON ep.class = 1
          AND ep.major_id = c.object_id
          AND ep.minor_id = c.column_id
          AND ep.name = N'MS_Description'
    WHERE s.name = :schema
      AND t.name IN (:tableList)
      AND t.is_ms_shipped = 0
    ORDER BY t.name, c.column_id
"""

private val LENGTH_TYPES = setOf("char", "varchar", "nchar", "nvarchar", "binary", "varbinary")
private val LOB_TYPES = setOf("text", "ntext", "image")
private val TEMPORAL_TYPES = setOf("time", "datetime", "datetime2", "smalldatetime", "datetimeoffset")

class SqlServerQueryColumnCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace,
    private val dialect: Dialect
) : Cmd<List<TableColumn>> {

    override fun execute(): List<TableColumn> {
        val list = sqlQuery.query(SQLSERVER_QUERY_COLUMN_SQL, SqlServerUtils.tableQueryParams(tableNameSpace))
        return list.map { row ->
            val dataType = (MapUtil.getStr(row, "data_type") ?: "").lowercase()
            val isAutoIncrement = row["is_identity"].asTrue()
            val isComputed = row["is_computed"].asTrue()
            val maxLength = MapUtil.getInt(row, "max_length", -1)
            val rawPrecision = MapUtil.getInt(row, "precision", 0)
            val rawScale = MapUtil.getInt(row, "scale", 0)

            val precision = when {
                dataType in LOB_TYPES -> -1
                dataType in LENGTH_TYPES -> when {
                    maxLength < 0 -> -1
                    dataType == "nchar" || dataType == "nvarchar" -> maxLength / 2
                    else -> maxLength
                }
                dataType in TEMPORAL_TYPES -> rawScale
                else -> rawPrecision
            }
            val charOctetLength = if (dataType in LENGTH_TYPES) maxLength else -1
            val columnType = TableColumnType(
                name = dataType,
                precision = precision,
                scale = rawScale,
                charOctetLength = charOctetLength,
                isAutoIncrement = isAutoIncrement,
            )

            val generatedColumnType = when {
                isComputed && row["is_persisted"].asTrue() -> GeneratedColumnType.STORED
                isComputed -> GeneratedColumnType.VIRTUAL
                else -> GeneratedColumnType.NONE
            }
            val expr = if (isComputed) {
                MapUtil.getStr(row, "computed_definition")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { QuoteStr.newQuoteStr(it, dialect) }
            } else null
            val defaultEl = if (isComputed) {
                null
            } else {
                MapUtil.getStr(row, "default_definition")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            }
            val remarks = MapUtil.getStr(row, "comment")?.takeIf { it.isNotBlank() }

            TableColumn(
                tableName = MapUtil.getStr(row, "table_name"),
                columnName = MapUtil.getStr(row, "column_name"),
                columnType = columnType,
                nonNull = !row["is_nullable"].asTrue(),
                defaultEl = defaultEl,
                remarks = remarks,
                expr = expr,
                isAutoIncrement = isAutoIncrement,
                generatedColumnType = generatedColumnType,
                compareDefaultEl = DefaultValueNormalizer.sqlExpressionDefaultKey(defaultEl),
            )
        }
    }
}
