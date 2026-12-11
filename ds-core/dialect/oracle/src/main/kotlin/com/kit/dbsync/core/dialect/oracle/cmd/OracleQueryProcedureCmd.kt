package com.kit.dbsync.core.dialect.oracle.cmd

import com.kit.dbsync.core.model.DbProcedure
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace

/**
 * 查询当前用户下的独立存储过程（USER_SOURCE.TYPE = 'PROCEDURE'），源码由 USER_SOURCE 按行拼接。
 * 包（PACKAGE / PACKAGE BODY）不属于存储过程，不在范围内。Oracle 字典不存储过程备注，comment 恒为 null。
 */
class OracleQueryProcedureCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbProcedure>> {
    override fun execute(): List<DbProcedure> {
        return sqlQuery.queryUserSource("PROCEDURE").map { (name, source) ->
            DbProcedure(name = name, source = source)
        }
    }
}
