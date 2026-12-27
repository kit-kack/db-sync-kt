package com.kit.dbsync.core.dialect.sqlserver.callback

import com.kit.dbsync.core.action.SqlChannelCallback
import com.kit.dbsync.core.action.SqlChannelCallbackChain
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.StatementType
import java.util.concurrent.atomic.AtomicBoolean

/**
 * SQL Server INSERT 段落前缀/后缀 SQL 回调。
 *
 * 含 IDENTITY 列的表在首次产生 INSERT（含 INSERT_GROUP）时，通过当前回调链输出一次
 * [SqlType.INSERT_PREFIX] 与 [SqlType.INSERT_SUFFIX]（SET IDENTITY_INSERT ... ON/OFF），
 * 之后同一张表的其余 INSERT 不再重复输出。
 */
internal class InsertSectionSqlChannelCallback : SqlChannelCallback {

    private val emitted = AtomicBoolean(false)

    override fun doCollect(
        chain: SqlChannelCallbackChain,
        sqlType: SqlType<*>,
        params: Any?
    ) {
        if (sqlType.sqlKey == SqlType.INSERT.sqlKey && sqlType.statementType == StatementType.DML) {
            if (emitted.compareAndSet(false, true)) {
                chain.collect(SqlType.INSERT_PREFIX)
                chain.collect(SqlType.INSERT_SUFFIX)
            }
        }
        chain.doCollect(sqlType, params)
    }
}
