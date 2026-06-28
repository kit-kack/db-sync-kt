// Created by kitkack on 2026/6/25.
package com.kit.dbsync.core.dialect.postgresql.cmd

import com.kit.dbsync.core.model.LiteTable
import com.kit.dbsync.core.query.*


private const val PG_QUERY_TABLE_SQL = """
    SELECT
        c.relname AS TABLE_NAME,
        d.description AS TABLE_COMMENT
    FROM pg_class c
    JOIN pg_namespace n ON n.oid = c.relnamespace
    LEFT JOIN pg_description d ON d.objoid = c.oid AND d.objsubid = 0
    WHERE c.relkind = 'r'
      AND n.nspname = :${SCHEMA_PARAM}
      AND c.relname IN (:${TABLE_LIST_PARAM})
    ORDER BY c.relname
"""


private const val PG_QUERY_ALL_TABLE_SQL = """
    SELECT
        c.relname AS TABLE_NAME,
        d.description AS TABLE_COMMENT
    FROM pg_class c
    JOIN pg_namespace n ON n.oid = c.relnamespace
    LEFT JOIN pg_description d ON d.objoid = c.oid AND d.objsubid = 0
    WHERE c.relkind = 'r'
      AND n.nspname = :${SCHEMA_PARAM}
    ORDER BY c.relname
"""

class PgQueryTableCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<LiteTable>> {
    override fun execute(): List<LiteTable> {
        val sql = if (tableNameSpace.tableNameList.isEmpty()) PG_QUERY_ALL_TABLE_SQL else PG_QUERY_TABLE_SQL
        val list = sqlQuery.query(
            sql, tableNameSpace.toMap()
        )
        return list.map {
            LiteTable(
                tableName = it["table_name"] as String,
                tableComment = it["table_comment"] as String?
            )
        }
    }
}
