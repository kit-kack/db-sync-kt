package com.kit.dbsync.core.dialect.oracle.cmd

import com.kit.dbsync.core.model.DbFunction
import com.kit.dbsync.core.query.Cmd
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace

/**
 * 查询当前用户下的独立函数（USER_SOURCE.TYPE = 'FUNCTION'），源码由 USER_SOURCE 按行拼接。
 * 包内函数不属于此范围。Oracle 字典不存储函数备注，comment 恒为 null。
 */
class OracleQueryFunctionCmd(
    private val sqlQuery: SqlQuery,
    private val tableNameSpace: TableNameSpace
) : Cmd<List<DbFunction>> {
    override fun execute(): List<DbFunction> {
        return sqlQuery.queryUserSource("FUNCTION").map { (name, source) ->
            DbFunction(name = name, source = source)
        }
    }
}
