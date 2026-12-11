package com.kit.dbsync.core.dialect.mysql.cmd

import com.kit.dbsync.core.model.TableTrigger
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace


private const val MYSQL_QUERY_TRIGGER_SQL = """
    SELECT TRIGGER_NAME AS trigger_name,
           EVENT_OBJECT_TABLE AS table_name,
           ACTION_TIMING AS action_timing,
           EVENT_MANIPULATION AS event_manipulation
    FROM information_schema.TRIGGERS
    WHERE TRIGGER_SCHEMA = database()
      AND EVENT_OBJECT_TABLE IN (:${TABLE_LIST_PARAM})
    ORDER BY EVENT_OBJECT_TABLE, TRIGGER_NAME
"""

private const val MYSQL_QUERY_ALL_TRIGGER_SQL = """
    SELECT TRIGGER_NAME AS trigger_name,
           EVENT_OBJECT_TABLE AS table_name,
           ACTION_TIMING AS action_timing,
           EVENT_MANIPULATION AS event_manipulation
    FROM information_schema.TRIGGERS
    WHERE TRIGGER_SCHEMA = database()
    ORDER BY EVENT_OBJECT_TABLE, TRIGGER_NAME
"""

/**
 * 查询触发器：从 information_schema.TRIGGERS 取所属表、触发时机与事件，
 * 再逐个执行 SHOW CREATE TRIGGER 取完整定义。tableNameList 为空时查询当前库全部触发器。
 */
class MysqlQueryTriggerCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<TableTrigger>> {
    override fun execute(): List<TableTrigger> {
        val sql = if (tableNameSpace.tableNameList.isEmpty()) MYSQL_QUERY_ALL_TRIGGER_SQL else MYSQL_QUERY_TRIGGER_SQL
        return sqlQuery.query(sql, tableNameSpace.toMap()).map { row ->
            val name = row["trigger_name"].toString()
            TableTrigger(
                tableName = row["table_name"].toString(),
                triggerName = name,
                triggerEvent = listOfNotNull(row["action_timing"]?.toString(), row["event_manipulation"]?.toString())
                    .joinToString(" ")
                    .ifEmpty { null },
                source = sqlQuery.queryShowCreate("TRIGGER", name),
            )
        }
    }
}
