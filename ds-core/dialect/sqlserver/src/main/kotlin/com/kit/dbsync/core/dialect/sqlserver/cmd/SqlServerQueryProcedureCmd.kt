package com.kit.dbsync.core.dialect.sqlserver.cmd

import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.DbProcedure
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace

private const val SQLSERVER_QUERY_PROCEDURE_SQL = """
    SELECT o.name AS procedure_name,
           sm.definition AS procedure_source,
           CAST(ep.value AS nvarchar(max)) AS procedure_comment
    FROM sys.objects o
    JOIN sys.schemas s ON s.schema_id = o.schema_id
    LEFT JOIN sys.sql_modules sm ON sm.object_id = o.object_id
    LEFT JOIN sys.extended_properties ep
           ON ep.class = 1
          AND ep.major_id = o.object_id
          AND ep.minor_id = 0
          AND ep.name = N'MS_Description'
    WHERE o.type = 'P'
      AND o.is_ms_shipped = 0
      AND s.name = :schema
    ORDER BY o.name
"""

/**
 * 查询存储过程：定义来自 sys.sql_modules.definition（NULL 表示加密）。
 */
class SqlServerQueryProcedureCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbProcedure>> {
    override fun execute(): List<DbProcedure> {
        return sqlQuery.query(SQLSERVER_QUERY_PROCEDURE_SQL, SqlServerUtils.tableQueryParams(tableNameSpace)).map { row ->
            DbProcedure(
                name = row["procedure_name"].toString(),
                source = row["procedure_source"]?.toString()?.trim().orEmpty(),
                comment = row["procedure_comment"]?.toString()?.takeIf { it.isNotBlank() },
            )
        }
    }
}
