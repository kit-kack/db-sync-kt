package com.kit.dbsync.core.dialect.postgresql.cmd

import com.kit.dbsync.core.model.DbProcedure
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

private const val PG_QUERY_PROCEDURE_SQL = """
    SELECT p.proname || '(' || pg_get_function_identity_arguments(p.oid) || ')' AS procedure_name,
           pg_get_functiondef(p.oid) AS procedure_source,
           obj_description(p.oid, 'pg_proc') AS procedure_comment
    FROM pg_proc p
             JOIN pg_namespace n ON n.oid = p.pronamespace
    WHERE n.nspname = :${SCHEMA_PARAM}
      AND p.prokind = 'p'
    ORDER BY p.proname
"""

/**
 * 查询存储过程。CREATE PROCEDURE 与 pg_proc.prokind 列均自 PostgreSQL 11 起才有，
 * 低版本没有 prokind 列时直接返回空列表。
 * PostgreSQL 允许同名重载，name 统一使用 "过程名(参数类型列表)" 作为唯一标识。
 */
class PgQueryProcedureCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbProcedure>> {
    override fun execute(): List<DbProcedure> {
        val hasProkind = sqlQuery.query(PG_HAS_PROKIND_SQL).firstOrNull()?.get("has_prokind")?.toString()
        if (hasProkind != "true") {
            return emptyList()
        }
        return sqlQuery.query(PG_QUERY_PROCEDURE_SQL, tableNameSpace.toMap()).map { row ->
            DbProcedure(
                name = row["procedure_name"].toString(),
                source = row["procedure_source"]?.toString()?.trim().orEmpty(),
                comment = row["procedure_comment"]?.toString()?.takeIf { it.isNotBlank() },
            )
        }
    }
}
