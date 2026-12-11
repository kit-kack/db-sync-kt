package com.kit.dbsync.core.dialect.postgresql.cmd

import com.kit.dbsync.core.model.TableTrigger
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.SCHEMA_PARAM
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace


private const val PG_QUERY_TRIGGER_COLUMNS = """
    SELECT c.relname AS table_name,
           t.tgname AS trigger_name,
           rtrim(
               (CASE WHEN (t.tgtype & 64) > 0 THEN 'INSTEAD OF' WHEN (t.tgtype & 2) > 0 THEN 'BEFORE' ELSE 'AFTER' END) || ' ' ||
               (CASE WHEN (t.tgtype & 4) > 0 THEN 'INSERT ' ELSE '' END) ||
               (CASE WHEN (t.tgtype & 16) > 0 THEN 'UPDATE ' ELSE '' END) ||
               (CASE WHEN (t.tgtype & 8) > 0 THEN 'DELETE ' ELSE '' END) ||
               (CASE WHEN (t.tgtype & 32) > 0 THEN 'TRUNCATE ' ELSE '' END)
           ) AS trigger_event,
           pg_get_triggerdef(t.oid) AS trigger_source
    FROM pg_trigger t
             JOIN pg_class c ON c.oid = t.tgrelid
             JOIN pg_namespace n ON n.oid = c.relnamespace
    WHERE NOT t.tgisinternal
      AND n.nspname = :${SCHEMA_PARAM}
"""

private const val PG_QUERY_TRIGGER_SQL = """
${PG_QUERY_TRIGGER_COLUMNS}
      AND c.relname IN (:${TABLE_LIST_PARAM})
    ORDER BY c.relname, t.tgname
"""

private const val PG_QUERY_ALL_TRIGGER_SQL = """
${PG_QUERY_TRIGGER_COLUMNS}
    ORDER BY c.relname, t.tgname
"""

/**
 * 查询触发器：pg_get_triggerdef 返回 CREATE TRIGGER 定义（不含触发器函数体，函数体需要另行获取），
 * 触发时机与事件由 tgtype 位标记还原。tableNameList 为空时查询当前 schema 下全部触发器。
 */
class PgQueryTriggerCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<TableTrigger>> {
    override fun execute(): List<TableTrigger> {
        val sql = if (tableNameSpace.tableNameList.isEmpty()) PG_QUERY_ALL_TRIGGER_SQL else PG_QUERY_TRIGGER_SQL
        return sqlQuery.query(sql, tableNameSpace.toMap()).map { row ->
            TableTrigger(
                tableName = row["table_name"].toString(),
                triggerName = row["trigger_name"].toString(),
                triggerEvent = row["trigger_event"]?.toString()?.takeIf { it.isNotBlank() },
                source = row["trigger_source"]?.toString()?.trim().orEmpty(),
            )
        }
    }
}
