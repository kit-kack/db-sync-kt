package com.kit.dbsync.core.gen.core

import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.LookupKey

/**
 * 链式收集数据类
 */
class Chain(val tableName: String) {
    val toDealDataList = mutableListOf<Pair<SqlType<*>, Any?>>()

    /**
     * 有参数的收集数据
     */
    fun <P> collect(sqlType: SqlType<LookupKey<P>>, params: P): Chain {
        toDealDataList.add(sqlType to params)
        return this
    }

    /**
     * 无参数的sql生成
     */
    fun collect(sqlType: SqlType<Unit>): Chain {
        toDealDataList.add(sqlType to null)
        return this
    }


    companion object {
        val EMPTY_CHAIN = Chain("")
    }
}

typealias CustomGenMap = Map<SqlType<*>, (sqlGenerator: SqlGenerator,Any?) -> String>
typealias CustomGenMutableMap = MutableMap<SqlType<*>, (sqlGenerator: SqlGenerator,Any?) -> String>