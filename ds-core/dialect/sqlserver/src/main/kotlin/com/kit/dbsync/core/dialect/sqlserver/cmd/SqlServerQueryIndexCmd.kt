package com.kit.dbsync.core.dialect.sqlserver.cmd

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.utils.asTrue

/**
 * sys.indexes / sys.index_columns 查询（type 1=聚集索引，2=非聚集索引）。
 * 包含键列顺序、DESC、INCLUDE 列、过滤条件（WHERE）、聚集属性、唯一约束标记。
 */
private const val SQLSERVER_QUERY_INDEX_SQL = """
    SELECT t.name AS table_name,
           i.name AS index_name,
           i.type_desc AS index_type,
           i.is_primary_key,
           i.is_unique,
           i.is_unique_constraint,
           i.filter_definition,
           CASE WHEN ic.is_included_column = 0
                THEN QUOTENAME(c.name) + CASE WHEN ic.is_descending_key = 1 THEN ' DESC' ELSE '' END
                ELSE NULL END AS key_column,
           CASE WHEN ic.is_included_column = 1 THEN QUOTENAME(c.name) ELSE NULL END AS included_column,
           ic.is_included_column,
           ic.key_ordinal,
           ic.index_column_id
    FROM sys.indexes i
    JOIN sys.tables t ON t.object_id = i.object_id
    JOIN sys.schemas s ON s.schema_id = t.schema_id
    JOIN sys.index_columns ic ON ic.object_id = i.object_id AND ic.index_id = i.index_id
    JOIN sys.columns c ON c.object_id = ic.object_id AND c.column_id = ic.column_id
    WHERE s.name = :schema
      AND t.name IN (:tableList)
      AND t.is_ms_shipped = 0
      AND i.is_hypothetical = 0
      AND i.type IN (1, 2)
    ORDER BY t.name, i.index_id, ic.is_included_column, ic.key_ordinal, ic.index_column_id
"""

class SqlServerQueryIndexCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace,
    private val dialect: Dialect
) : Cmd<List<TableIndex>> {

    override fun execute(): List<TableIndex> {
        val list = sqlQuery.query(SQLSERVER_QUERY_INDEX_SQL, SqlServerUtils.tableQueryParams(tableNameSpace))
        return list.groupBy { it["table_name"].toString() + "###" + it["index_name"].toString() }
            .map { group ->
                val first = group.value.first()
                val tableName = first["table_name"].toString()
                val indexName = first["index_name"].toString()
                val isPrimary = first["is_primary_key"].asTrue()
                val isUnique = first["is_unique"].asTrue()
                val isUniqueConstraint = first["is_unique_constraint"].asTrue()
                val indexTypeDesc = first["index_type"]?.toString()?.uppercase().orEmpty()

                val indexType = when {
                    isPrimary -> IndexType.PRIMARY
                    isUnique || isUniqueConstraint -> IndexType.UNIQUE
                    else -> IndexType.NORMAL
                }
                val keyColumns = group.value
                    .filter { !it["is_included_column"].asTrue() }
                    .mapNotNull { it["key_column"]?.toString()?.takeIf { column -> column.isNotBlank() } }
                    .map { QuoteStr.newQuoteStr(it, dialect) }
                val includedColumns = group.value
                    .filter { it["is_included_column"].asTrue() }
                    .mapNotNull { it["included_column"]?.toString()?.takeIf { column -> column.isNotBlank() } }
                    .joinToString(", ")
                val filterDefinition = first["filter_definition"]?.toString()?.takeIf { it.isNotBlank() }

                TableIndex(
                    tableName = tableName,
                    indexName = indexName,
                    type = indexType,
                    columnOrElList = keyColumns,
                ).also {
                    it.attrs[TableIndex.SQLSERVER_IS_CLUSTERED] = indexTypeDesc == "CLUSTERED"
                    if (isUniqueConstraint) {
                        it.attrs[TableIndex.SQLSERVER_IS_UNIQUE_CONSTRAINT] = true
                    }
                    if (includedColumns.isNotBlank()) {
                        it.attrs[TableIndex.SQLSERVER_INCLUDED_COLUMNS] =
                            QuoteStr.newQuoteStr(includedColumns, dialect)
                    }
                    if (filterDefinition != null) {
                        it.attrs[TableIndex.COMMON_FILTER_CONDITION] =
                            QuoteStr.newQuoteStr(filterDefinition, dialect)
                    }
                }
            }
    }
}
