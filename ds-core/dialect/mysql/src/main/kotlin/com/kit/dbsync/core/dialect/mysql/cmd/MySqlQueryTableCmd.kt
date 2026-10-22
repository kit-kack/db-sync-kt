// Created by kitkack on 2026/6/25.
package com.kit.dbsync.core.dialect.mysql.cmd

import com.kit.dbsync.core.model.LiteTable
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace


private const val MYSQL_QUERY_TABLE_SQL = """
    SELECT TABLE_NAME,
           TABLE_SCHEMA,
           ENGINE,
           TABLE_COLLATION,
           TABLE_COMMENT
    FROM information_schema.tables
    where TABLE_SCHEMA = database() AND TABLE_NAME in (:${TABLE_LIST_PARAM})
      AND TABLE_TYPE = 'BASE TABLE'
    ORDER BY TABLE_NAME
"""

private const val MYSQL_QUERY_ALL_TABLE_SQL = """
    SELECT TABLE_NAME,
           TABLE_SCHEMA,
           ENGINE,
           TABLE_COLLATION,
           TABLE_COMMENT
    FROM information_schema.tables
    where TABLE_SCHEMA = database()
      AND TABLE_TYPE = 'BASE TABLE'
    ORDER BY TABLE_NAME
"""

class MySqlQueryTableCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<LiteTable>> {
    override fun execute(): List<LiteTable> {
        val sql = if (tableNameSpace.tableNameList.isEmpty()) MYSQL_QUERY_ALL_TABLE_SQL else MYSQL_QUERY_TABLE_SQL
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