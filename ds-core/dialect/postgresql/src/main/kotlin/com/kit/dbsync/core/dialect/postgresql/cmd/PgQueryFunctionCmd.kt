package com.kit.dbsync.core.dialect.postgresql.cmd

import com.kit.dbsync.core.model.DbFunction
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.SCHEMA_PARAM
import com.kit.dbsync.core.query.TableNameSpace


private const val PG_HAS_PROKIND_SQL = """
    SELECT EXISTS (
        SELECT 1 FROM pg_catalog.pg_attribute
        WHERE attrelid = 'pg_catalog.pg_proc'::regclass
          AND attname = 'prokind'
    ) AS has_prokind
"""

private const val PG_QUERY_FUNCTION_COLUMNS = """
    SELECT p.proname || '(' || pg_get_function_identity_arguments(p.oid) || ')' AS function_name,
           pg_get_functiondef(p.oid) AS function_source,
           obj_description(p.oid, 'pg_proc') AS function_comment
    FROM pg_proc p
             JOIN pg_namespace n ON n.oid = p.pronamespace
    WHERE n.nspname = :${SCHEMA_PARAM}
      AND NOT EXISTS (SELECT 1 FROM pg_depend d WHERE d.objid = p.oid AND d.deptype = 'e')
"""

/**
 * 普通函数（排除聚合、窗口、存储过程与扩展自带的函数）。
 * PostgreSQL 11+ 用 prokind = 'f' 判断；低版本没有 prokind 列，退回 proisagg / proiswindow 判断。
 * name 使用 "函数名(参数类型列表)" 作为唯一标识，同名重载不会互相覆盖。
 */
class PgQueryFunctionCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbFunction>> {
    override fun execute(): List<DbFunction> {
        val hasProkind = sqlQuery.query(PG_HAS_PROKIND_SQL).firstOrNull()?.get("has_prokind")?.toString() == "true"
        val condition = if (hasProkind) "p.prokind = 'f'" else "NOT p.proisagg AND NOT p.proiswindow"
        val sql = """
${PG_QUERY_FUNCTION_COLUMNS}
      AND $condition
    ORDER BY function_name
"""
        return sqlQuery.query(sql, tableNameSpace.toMap()).map { row ->
            DbFunction(
                name = row["function_name"].toString(),
                source = row["function_source"]?.toString()?.trim().orEmpty(),
                comment = row["function_comment"]?.toString()?.takeIf { it.isNotBlank() },
            )
        }
    }
}
