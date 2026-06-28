package com.kit.dbsync.core.dialect.oracle.cmd

import com.kit.dbsync.core.model.LiteTable
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TABLE_LIST_PARAM
import com.kit.dbsync.core.query.TableNameSpace


private const val ORACLE_QUERY_TABLE_SQL = """
    SELECT
        t.TABLE_NAME,
        tc.COMMENTS AS TABLE_COMMENT
    FROM USER_TABLES t
    LEFT JOIN USER_TAB_COMMENTS tc ON t.TABLE_NAME = tc.TABLE_NAME
    WHERE t.TABLE_NAME IN (:${TABLE_LIST_PARAM})
    ORDER BY t.TABLE_NAME
"""

private const val ORACLE_QUERY_ALL_TABLE_SQL = """
    SELECT
        t.TABLE_NAME,
        tc.COMMENTS AS TABLE_COMMENT
    FROM USER_TABLES t
    LEFT JOIN USER_TAB_COMMENTS tc ON t.TABLE_NAME = tc.TABLE_NAME
    ORDER BY t.TABLE_NAME
"""

class OracleQueryTableCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<LiteTable>> {
    override fun execute(): List<LiteTable> {
        val sql = if (tableNameSpace.tableNameList.isEmpty()) ORACLE_QUERY_ALL_TABLE_SQL else ORACLE_QUERY_TABLE_SQL
        val list = sqlQuery.query(
            sql, mapOf(
                TABLE_LIST_PARAM to tableNameSpace.tableNameList.map { it.uppercase() }
            )
        )
        return list.map {
            LiteTable(
                tableName = it["table_name"] as String,
                tableComment = it["table_comment"] as String?
            )
        }
    }
}
