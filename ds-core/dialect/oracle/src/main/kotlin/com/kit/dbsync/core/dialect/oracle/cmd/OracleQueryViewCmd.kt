package com.kit.dbsync.core.dialect.oracle.cmd

import com.kit.dbsync.core.model.DbView
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace


private const val ORACLE_QUERY_VIEW_COMMENT_SQL = """
    SELECT tc.TABLE_NAME AS view_name,
           tc.COMMENTS AS view_comment
    FROM USER_TAB_COMMENTS tc
    WHERE tc.TABLE_TYPE = 'VIEW'
"""

/**
 * 查询当前用户下的视图：源码取 USER_SOURCE（TYPE = 'VIEW'）按行拼接，备注取 USER_TAB_COMMENTS。
 * 物化视图不在范围内。
 */
class OracleQueryViewCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbView>> {
    override fun execute(): List<DbView> {
        val sourceMap = sqlQuery.queryUserSource("VIEW")
        if (sourceMap.isEmpty()) {
            return emptyList()
        }
        val commentMap = sqlQuery.query(ORACLE_QUERY_VIEW_COMMENT_SQL).associate {
            it["view_name"].toString() to it["view_comment"]?.toString()?.takeIf { c -> c.isNotBlank() }
        }
        return sourceMap.map { (name, source) ->
            DbView(name = name, source = source, comment = commentMap[name])
        }
    }
}
