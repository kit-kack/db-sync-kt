// Created by kitkack on 2026/9/8.
package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.ConfigFlyweightImpl
import com.kit.dbsync.core.gen.core.CustomGenMap
import com.kit.dbsync.core.result.SqlResult
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.LookupKey
import java.io.Closeable
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicReference

internal class DefaultSqlChannel(
    private val lowercaseTableName: String,
    private val configFlyweight: ConfigFlyweightImpl
): SqlChannel, Closeable {
    val sqlGenerator = configFlyweight.createSqlGenerator(lowercaseTableName)

    val customGenMap = AtomicReference<CustomGenMap>()

    val callbackList = CopyOnWriteArraySet<SqlChannelCallback>()

    /**
     * 有参数的收集数据
     */
    override fun <P> collect(
        sqlType: SqlType<LookupKey<P>>,
        params: P
    ) {
        doCollect(sqlType, params)
    }

    /**
     * 无参数的sql生成
     */
    override fun collect(sqlType: SqlType<Unit>) {
        doCollect(sqlType, null)
    }


    private fun doCollect(sqlType: SqlType<*>, params: Any?){
        callbackList.forEach {
            if(!it.doCollect(this,sqlType, null)){
                return
            }
        }
        val customGen = customGenMap.get()[sqlType]
        if (customGen != null) {
            val sql = customGen.invoke(sqlGenerator,params)
            if (sql.isNotBlank()) {
                this.writeSqlResult(SqlResult(sqlType, sql))
            }
        } else {
            sqlGenerator.unsafeGenSql(sqlType, params)
                .ifValid {
                    this.writeSqlResult(it)
                }
        }
    }


    /**
     * 写入SQL结果
     */
    private fun writeSqlResult(result: SqlResult) {
        configFlyweight.sqlStorageDeque.forEach {
            it.writeRawSql(result,lowercaseTableName)
        }
    }

    override fun close() {
        callbackList.forEach {
            if(it is Closeable){
                it.close()
            }
        }
        callbackList.clear()
    }
}