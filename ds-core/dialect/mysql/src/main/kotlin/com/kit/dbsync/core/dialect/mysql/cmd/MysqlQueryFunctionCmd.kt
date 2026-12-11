package com.kit.dbsync.core.dialect.mysql.cmd

import com.kit.dbsync.core.model.DbFunction
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace


private const val MYSQL_QUERY_FUNCTION_SQL = """
    SELECT ROUTINE_NAME AS routine_name,
           ROUTINE_COMMENT AS routine_comment
    FROM information_schema.ROUTINES
    WHERE ROUTINE_SCHEMA = database()
      AND ROUTINE_TYPE = 'FUNCTION'
    ORDER BY ROUTINE_NAME
"""

/**
 * 查询函数：先从 information_schema.ROUTINES 取名称与备注，再逐个执行 SHOW CREATE FUNCTION 取完整定义
 */
class MysqlQueryFunctionCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbFunction>> {
    override fun execute(): List<DbFunction> {
        return sqlQuery.query(MYSQL_QUERY_FUNCTION_SQL, tableNameSpace.toMap()).map { row ->
            val name = row["routine_name"].toString()
            DbFunction(
                name = name,
                source = sqlQuery.queryShowCreate("FUNCTION", name),
                comment = row["routine_comment"]?.toString()?.takeIf { it.isNotBlank() },
            )
        }
    }
}
