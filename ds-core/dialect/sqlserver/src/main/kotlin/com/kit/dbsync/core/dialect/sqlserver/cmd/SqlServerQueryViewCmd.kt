package com.kit.dbsync.core.dialect.sqlserver.cmd

import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.DbView
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace

private const val SQLSERVER_QUERY_VIEW_SQL = """
    SELECT v.name AS view_name,
           sm.definition AS view_source,
           CAST(ep.value AS nvarchar(max)) AS view_comment
    FROM sys.views v
    JOIN sys.schemas s ON s.schema_id = v.schema_id
    LEFT JOIN sys.sql_modules sm ON sm.object_id = v.object_id
    LEFT JOIN sys.extended_properties ep
           ON ep.class = 1
          AND ep.major_id = v.object_id
          AND ep.minor_id = 0
          AND ep.name = N'MS_Description'
    WHERE v.is_ms_shipped = 0
      AND s.name = :schema
    ORDER BY v.name
"""

/**
 * 查询视图：定义来自 sys.sql_modules.definition（NULL 表示加密）。
 */
class SqlServerQueryViewCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbView>> {
    override fun execute(): List<DbView> {
        return sqlQuery.query(SQLSERVER_QUERY_VIEW_SQL, SqlServerUtils.tableQueryParams(tableNameSpace)).map { row ->
            DbView(
                name = row["view_name"].toString(),
                source = row["view_source"]?.toString()?.trim().orEmpty(),
                comment = row["view_comment"]?.toString()?.takeIf { it.isNotBlank() },
            )
        }
    }
}
