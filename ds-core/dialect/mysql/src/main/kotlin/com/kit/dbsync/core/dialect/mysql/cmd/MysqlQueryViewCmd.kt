package com.kit.dbsync.core.dialect.mysql.cmd

import com.kit.dbsync.core.model.DbView
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace


private const val MYSQL_QUERY_VIEW_SQL = """
    SELECT v.TABLE_NAME AS view_name,
           t.TABLE_COMMENT AS view_comment
    FROM information_schema.VIEWS v
             LEFT JOIN information_schema.TABLES t
                       ON t.TABLE_SCHEMA = v.TABLE_SCHEMA AND t.TABLE_NAME = v.TABLE_NAME AND t.TABLE_TYPE = 'VIEW'
    WHERE v.TABLE_SCHEMA = database()
    ORDER BY v.TABLE_NAME
"""

/**
 * 查询当前库的视图：先从 information_schema.VIEWS 取名称（备注取自 information_schema.TABLES.TABLE_COMMENT，VIEWS 本身没有备注列），
 * 再逐个执行 SHOW CREATE VIEW 取完整定义
 * （SHOW CREATE VIEW 需要 SHOW VIEW 权限）
 */
class MysqlQueryViewCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbView>> {
    override fun execute(): List<DbView> {
        return sqlQuery.query(MYSQL_QUERY_VIEW_SQL, tableNameSpace.toMap()).map { row ->
            val name = row["view_name"].toString()
            DbView(
                name = name,
                source = sqlQuery.queryShowCreate("VIEW", name),
                comment = row["view_comment"]?.toString()?.takeIf { it.isNotBlank() },
            )
        }
    }
}
