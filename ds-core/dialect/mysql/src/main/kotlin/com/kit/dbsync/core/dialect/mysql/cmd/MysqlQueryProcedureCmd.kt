package com.kit.dbsync.core.dialect.mysql.cmd

import com.kit.dbsync.core.model.DbProcedure
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace


private const val MYSQL_QUERY_PROCEDURE_SQL = """
    SELECT ROUTINE_NAME AS routine_name,
           ROUTINE_COMMENT AS routine_comment
    FROM information_schema.ROUTINES
    WHERE ROUTINE_SCHEMA = database()
      AND ROUTINE_TYPE = 'PROCEDURE'
    ORDER BY ROUTINE_NAME
"""

/**
 * 查询存储过程：先从 information_schema.ROUTINES 取名称与备注，
 * 再逐个执行 SHOW CREATE PROCEDURE 取完整定义（ROUTINE_DEFINITION 只有过程体、不含参数头，不能直接作为建过程语句）。
 */
class MysqlQueryProcedureCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbProcedure>> {
    override fun execute(): List<DbProcedure> {
        return sqlQuery.query(MYSQL_QUERY_PROCEDURE_SQL, tableNameSpace.toMap()).map { row ->
            val name = row["routine_name"].toString()
            DbProcedure(
                name = name,
                source = sqlQuery.queryShowCreate("PROCEDURE", name),
                comment = row["routine_comment"]?.toString()?.takeIf { it.isNotBlank() },
            )
        }
    }
}
