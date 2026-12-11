package com.kit.dbsync.core.dialect.postgresql.cmd

import com.kit.dbsync.core.model.DbView
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.SCHEMA_PARAM
import com.kit.dbsync.core.query.TableNameSpace


private const val PG_QUERY_VIEW_SQL = """
    SELECT c.relname AS view_name,
           'CREATE VIEW ' || quote_ident(c.relname) || ' AS ' || chr(10) || pg_get_viewdef(c.oid) AS view_source,
           obj_description(c.oid, 'pg_class') AS view_comment
    FROM pg_class c
             JOIN pg_namespace n ON n.oid = c.relnamespace
    WHERE c.relkind = 'v'
      AND n.nspname = :${SCHEMA_PARAM}
    ORDER BY c.relname
"""

/**
 * 查询普通视图（relkind = 'v'，不含物化视图）。
 * PostgreSQL 不保存原始 CREATE VIEW 文本，这里用 pg_get_viewdef 的查询体拼成 "CREATE VIEW name AS ..."，
 * 语义等价（列别名已包含在查询体中）。
 */
class PgQueryViewCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbView>> {
    override fun execute(): List<DbView> {
        return sqlQuery.query(PG_QUERY_VIEW_SQL, tableNameSpace.toMap()).map { row ->
            DbView(
                name = row["view_name"].toString(),
                source = row["view_source"]?.toString()?.trim().orEmpty(),
                comment = row["view_comment"]?.toString()?.takeIf { it.isNotBlank() },
            )
        }
    }
}
