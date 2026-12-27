package com.kit.dbsync.core.dialect.sqlserver.cmd

import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.LiteTable
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace

private const val SQLSERVER_QUERY_TABLE_COLUMNS = """
    SELECT t.name AS table_name,
           CAST(ep.value AS nvarchar(max)) AS table_comment
    FROM sys.tables t
    JOIN sys.schemas s ON s.schema_id = t.schema_id
    LEFT JOIN sys.extended_properties ep
           ON ep.class = 1
          AND ep.major_id = t.object_id
          AND ep.minor_id = 0
          AND ep.name = N'MS_Description'
    WHERE s.name = :schema
      AND t.is_ms_shipped = 0
"""

private const val SQLSERVER_QUERY_ALL_TABLE_SQL = """
$SQLSERVER_QUERY_TABLE_COLUMNS
    ORDER BY t.name
"""

private const val SQLSERVER_QUERY_TABLE_SQL = """
$SQLSERVER_QUERY_TABLE_COLUMNS
      AND t.name IN (:${TABLE_LIST_PARAM})
    ORDER BY t.name
"""

class SqlServerQueryTableCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<LiteTable>> {
    override fun execute(): List<LiteTable> {
        val sql = if (tableNameSpace.tableNameList.isEmpty()) SQLSERVER_QUERY_ALL_TABLE_SQL else SQLSERVER_QUERY_TABLE_SQL
        val list = sqlQuery.query(sql, SqlServerUtils.tableQueryParams(tableNameSpace))
        return list.map {
            LiteTable(
                tableName = it["table_name"] as String,
                tableComment = it["table_comment"]?.toString()?.takeIf { comment -> comment.isNotBlank() }
            )
        }
    }
}
