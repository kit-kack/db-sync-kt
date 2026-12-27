package com.kit.dbsync.core.dialect.sqlserver.cmd

import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.TableTrigger
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.utils.asTrue

/**
 * DML 触发器（parent_class = 1）。一行对应一个触发事件，在 Kotlin 侧按触发器聚合。
 */
private const val SQLSERVER_QUERY_TRIGGER_COLUMNS = """
    SELECT po.name AS table_name,
           tr.name AS trigger_name,
           tr.is_instead_of_trigger,
           te.type_desc AS event_type,
           sm.definition AS trigger_source
    FROM sys.triggers tr
    JOIN sys.objects po ON po.object_id = tr.parent_id
    JOIN sys.schemas s ON s.schema_id = po.schema_id
    LEFT JOIN sys.sql_modules sm ON sm.object_id = tr.object_id
    LEFT JOIN sys.trigger_events te ON te.object_id = tr.object_id
    WHERE tr.parent_class = 1
      AND tr.is_ms_shipped = 0
      AND s.name = :schema
"""

private const val SQLSERVER_QUERY_TRIGGER_SQL = """
$SQLSERVER_QUERY_TRIGGER_COLUMNS
      AND po.name IN (:${TABLE_LIST_PARAM})
    ORDER BY po.name, tr.name, te.type
"""

private const val SQLSERVER_QUERY_ALL_TRIGGER_SQL = """
$SQLSERVER_QUERY_TRIGGER_COLUMNS
    ORDER BY po.name, tr.name, te.type
"""

class SqlServerQueryTriggerCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<TableTrigger>> {
    override fun execute(): List<TableTrigger> {
        val sql = if (tableNameSpace.tableNameList.isEmpty()) SQLSERVER_QUERY_ALL_TRIGGER_SQL else SQLSERVER_QUERY_TRIGGER_SQL
        val list = sqlQuery.query(sql, SqlServerUtils.tableQueryParams(tableNameSpace))
        return list.groupBy { it["table_name"].toString() + "###" + it["trigger_name"].toString() }
            .map { group ->
                val first = group.value.first()
                val events = group.value
                    .mapNotNull { it["event_type"]?.toString()?.takeIf { event -> event.isNotBlank() } }
                    .distinct()
                val timing = if (first["is_instead_of_trigger"].asTrue()) "INSTEAD OF" else "AFTER"
                val triggerEvent = if (events.isEmpty()) timing else "$timing ${events.joinToString(" OR ")}"
                TableTrigger(
                    tableName = first["table_name"].toString(),
                    triggerName = first["trigger_name"].toString(),
                    triggerEvent = triggerEvent,
                    source = first["trigger_source"]?.toString()?.trim().orEmpty(),
                )
            }
    }
}
