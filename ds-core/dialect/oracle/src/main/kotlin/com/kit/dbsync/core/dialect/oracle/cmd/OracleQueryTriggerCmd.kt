package com.kit.dbsync.core.dialect.oracle.cmd

import com.kit.dbsync.core.model.TableTrigger
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace


private const val ORACLE_QUERY_TRIGGER_SQL = """
    SELECT t.TRIGGER_NAME AS trigger_name,
           t.TABLE_NAME AS table_name,
           t.TRIGGER_TYPE AS trigger_type,
           t.TRIGGERING_EVENT AS triggering_event
    FROM USER_TRIGGERS t
    WHERE t.TABLE_NAME IN (:${TABLE_LIST_PARAM})
    ORDER BY t.TABLE_NAME, t.TRIGGER_NAME
"""

private const val ORACLE_QUERY_ALL_TRIGGER_SQL = """
    SELECT t.TRIGGER_NAME AS trigger_name,
           t.TABLE_NAME AS table_name,
           t.TRIGGER_TYPE AS trigger_type,
           t.TRIGGERING_EVENT AS triggering_event
    FROM USER_TRIGGERS t
    ORDER BY t.TABLE_NAME, t.TRIGGER_NAME
"""

/**
 * 查询当前用户下的触发器：USER_TRIGGERS 提供所属表、触发类型与事件；
 * 源码取 USER_SOURCE（TYPE = 'TRIGGER'）按行拼接，而不是 TRIGGER_BODY（LONG 列，且不含触发器头）。
 * 字典中找不到源码的触发器 source 为空串。tableNameList 为空时查询全部触发器。
 */
class OracleQueryTriggerCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<TableTrigger>> {
    override fun execute(): List<TableTrigger> {
        val sql = if (tableNameSpace.tableNameList.isEmpty()) ORACLE_QUERY_ALL_TRIGGER_SQL else ORACLE_QUERY_TRIGGER_SQL
        val list = sqlQuery.query(
            sql, mapOf(
                TABLE_LIST_PARAM to tableNameSpace.tableNameList.map { it.uppercase() }
            )
        )
        val sourceMap = if (list.isEmpty()) emptyMap() else sqlQuery.queryUserSource("TRIGGER")
        return list.map { row ->
            val name = row["trigger_name"].toString()
            TableTrigger(
                tableName = row["table_name"].toString(),
                triggerName = name,
                triggerEvent = listOfNotNull(row["trigger_type"]?.toString(), row["triggering_event"]?.toString())
                    .joinToString(" ")
                    .ifEmpty { null },
                source = sourceMap[name] ?: sourceMap[name.uppercase()].orEmpty(),
            )
        }
    }
}
