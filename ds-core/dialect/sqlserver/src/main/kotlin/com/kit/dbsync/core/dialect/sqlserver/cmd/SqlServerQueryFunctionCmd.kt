package com.kit.dbsync.core.dialect.sqlserver.cmd

import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.DbFunction
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace

/**
 * SQL 标量函数 FN、内联表值函数 IF、表值函数 TF；CLR 函数不纳入。
 */
private const val SQLSERVER_QUERY_FUNCTION_SQL = """
    SELECT o.name AS function_name,
           sm.definition AS function_source,
           CAST(ep.value AS nvarchar(max)) AS function_comment
    FROM sys.objects o
    JOIN sys.schemas s ON s.schema_id = o.schema_id
    LEFT JOIN sys.sql_modules sm ON sm.object_id = o.object_id
    LEFT JOIN sys.extended_properties ep
           ON ep.class = 1
          AND ep.major_id = o.object_id
          AND ep.minor_id = 0
          AND ep.name = N'MS_Description'
    WHERE o.type IN ('FN', 'IF', 'TF')
      AND o.is_ms_shipped = 0
      AND s.name = :schema
    ORDER BY o.name
"""

class SqlServerQueryFunctionCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbFunction>> {
    override fun execute(): List<DbFunction> {
        return sqlQuery.query(SQLSERVER_QUERY_FUNCTION_SQL, SqlServerUtils.tableQueryParams(tableNameSpace)).map { row ->
            DbFunction(
                name = row["function_name"].toString(),
                source = row["function_source"]?.toString()?.trim().orEmpty(),
                comment = row["function_comment"]?.toString()?.takeIf { it.isNotBlank() },
            )
        }
    }
}
