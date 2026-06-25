// Created by kitkack on 2026/6/25.
package com.kit.dbsync.core.dialect.mysql.cmd

import com.kit.dbsync.core.model.LiteTable
import com.kit.dbsync.core.query.*


private const val MYSQL_QUERY_TABLE_SQL = """
    SELECT TABLE_NAME,
           TABLE_SCHEMA,
           ENGINE,
           TABLE_COLLATION,
           TABLE_COMMENT
    FROM information_schema.tables
    where TABLE_SCHEMA = database() AND TABLE_NAME in :${TABLE_LIST_PARAM}
"""

class MySqlQueryTableCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<LiteTable>> {
    override fun execute(): List<LiteTable> {
        val list = sqlQuery.query(
            MYSQL_QUERY_TABLE_SQL, mapOf(
                SCHEMA_PARAM to tableNameSpace.schemaName!!,
                TABLE_LIST_PARAM to tableNameSpace.tableNameList
            )
        )
        return list.map {
            LiteTable(
                tableName = it["TABLE_NAME"] as String,
                tableComment = it["TABLE_COMMENT"] as String?
            )
        }
    }
}